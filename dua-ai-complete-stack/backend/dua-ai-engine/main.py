import asyncio
import os
from datetime import datetime, timezone
from typing import AsyncGenerator, List, Literal, Optional
from uuid import uuid4

from fastapi import FastAPI, Header, HTTPException, Query, Request
from fastapi.responses import StreamingResponse
from google import genai
from google.genai import errors, types
from pydantic import BaseModel, Field
from supabase import Client, create_client

app = FastAPI(title="dua-ai-engine", version="1.2.0")

# Environment variables
GEMINI_API_KEY = os.getenv("GEMINI_API_KEY")
DEFAULT_MODEL_NAME = os.getenv("MODEL_NAME", "gemini-3.8-flash")
SUPABASE_URL = os.getenv("SUPABASE_URL")
SUPABASE_SERVICE_ROLE_KEY = os.getenv("SUPABASE_SERVICE_ROLE_KEY")
REQUIRE_APP_CHECK = os.getenv("REQUIRE_APP_CHECK", "false").lower() == "true"
MAX_HISTORY_MESSAGES = int(os.getenv("MAX_HISTORY_MESSAGES", "20"))

if not GEMINI_API_KEY:
    raise RuntimeError("GEMINI_API_KEY environment variable missing hai.")
if not SUPABASE_URL or not SUPABASE_SERVICE_ROLE_KEY:
    raise RuntimeError("SUPABASE_URL ya SUPABASE_SERVICE_ROLE_KEY missing hai.")

genai_client = genai.Client(api_key=GEMINI_API_KEY)
supabase: Client = create_client(SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY)


# --- Pydantic Models (Exact match with Android Ktor Models) ---

class ChatStreamRequest(BaseModel):
    prompt: str = Field(..., min_length=1, max_length=32000)
    conversation_id: Optional[str] = None
    thinking_level: Literal["low", "medium", "high"] = "medium"
    model_override: Optional[str] = None


class SseChunkPayload(BaseModel):
    text: str = ""
    code: Optional[int] = None
    message: Optional[str] = None
    conversation_id: Optional[str] = None


class ConversationSummary(BaseModel):
    id: str
    title: Optional[str] = "New Chat"
    created_at: str
    updated_at: str


class ConversationListResponse(BaseModel):
    conversations: List[ConversationSummary]


class MessageRecord(BaseModel):
    id: str
    conversation_id: str
    role: Literal["user", "model"]
    content: str
    thought_summary: Optional[str] = None
    model_used: Optional[str] = None
    created_at: str


class MessageListResponse(BaseModel):
    conversation_id: str
    messages: List[MessageRecord]


# --- Supabase Sync Helpers (called via asyncio.to_thread) ---

def _db_ensure_conversation(conversation_id: Optional[str], first_prompt: str) -> str:
    if conversation_id:
        res = (
            supabase.table("conversations")
            .select("id")
            .eq("id", conversation_id)
            .limit(1)
            .execute()
        )
        if res.data:
            return conversation_id

    new_id = conversation_id or str(uuid4())
    title = first_prompt.strip().replace("\n", " ")[:60] or "New Chat"
    supabase.table("conversations").insert({"id": new_id, "title": title}).execute()
    return new_id


def _db_fetch_recent_history(conversation_id: str, limit: int) -> List[types.Content]:
    res = (
        supabase.table("messages")
        .select("role, content")
        .eq("conversation_id", conversation_id)
        .order("created_at", desc=True)
        .limit(limit)
        .execute()
    )
    rows = list(reversed(res.data or []))
    contents: List[types.Content] = []
    for row in rows:
        role = "model" if row["role"] == "model" else "user"
        text_val = (row.get("content") or "").strip()
        if text_val:
            contents.append(
                types.Content(
                    role=role,
                    parts=[types.Part.from_text(text=text_val)],
                )
            )
    return contents


def _db_insert_message(
    conversation_id: str,
    role: Literal["user", "model"],
    content: str,
    thought_summary: Optional[str] = None,
    model_used: Optional[str] = None,
) -> None:
    payload = {
        "conversation_id": conversation_id,
        "role": role,
        "content": content,
    }
    if thought_summary:
        payload["thought_summary"] = thought_summary
    if model_used:
        payload["model_used"] = model_used

    supabase.table("messages").insert(payload).execute()
    supabase.table("conversations").update(
        {"updated_at": datetime.now(timezone.utc).isoformat()}
    ).eq("id", conversation_id).execute()


def _db_list_conversations(limit: int, offset: int) -> List[dict]:
    res = (
        supabase.table("conversations")
        .select("id, title, created_at, updated_at")
        .order("updated_at", desc=True)
        .range(offset, offset + limit - 1)
        .execute()
    )
    return res.data or []


def _db_get_conversation_messages(conversation_id: str, limit: int) -> List[dict]:
    res = (
        supabase.table("messages")
        .select("id, conversation_id, role, content, thought_summary, model_used, created_at")
        .eq("conversation_id", conversation_id)
        .order("created_at", desc=False)
        .limit(limit)
        .execute()
    )
    return res.data or []


def _db_delete_conversation(conversation_id: str) -> None:
    supabase.table("conversations").delete().eq("id", conversation_id).execute()


# --- SSE & Gemini Helpers ---

def format_sse(event_name: str, payload: SseChunkPayload) -> str:
    data_str = payload.model_dump_json(exclude_none=True)
    return f"event: {event_name}\ndata: {data_str}\n\n"


def build_thinking_config(level: str) -> types.ThinkingConfig:
    level_map = {
        "low": types.ThinkingLevel.LOW,
        "medium": types.ThinkingLevel.MEDIUM,
        "high": types.ThinkingLevel.HIGH,
    }
    return types.ThinkingConfig(
        include_thoughts=True,
        thinking_level=level_map.get(level, types.ThinkingLevel.MEDIUM),
    )


# --- Stream Generator ---

async def generate_gemini_sse(
    http_request: Request,
    chat_req: ChatStreamRequest,
) -> AsyncGenerator[str, None]:
    target_model = chat_req.model_override or DEFAULT_MODEL_NAME
    thought_chunks: List[str] = []
    answer_chunks: List[str] = []
    conv_id: Optional[str] = None

    try:
        conv_id = await asyncio.to_thread(
            _db_ensure_conversation, chat_req.conversation_id, chat_req.prompt
        )
        history_contents = await asyncio.to_thread(
            _db_fetch_recent_history, conv_id, MAX_HISTORY_MESSAGES
        )

        await asyncio.to_thread(_db_insert_message, conv_id, "user", chat_req.prompt)
        history_contents.append(
            types.Content(
                role="user",
                parts=[types.Part.from_text(text=chat_req.prompt)],
            )
        )

        config = types.GenerateContentConfig(
            thinking_config=build_thinking_config(chat_req.thinking_level),
            temperature=0.7,
        )

        stream = await genai_client.aio.models.generate_content_stream(
            model=target_model,
            contents=history_contents,
            config=config,
        )

        async for chunk in stream:
            if await http_request.is_disconnected():
                break

            candidates = getattr(chunk, "candidates", None) or []
            if not candidates:
                continue

            content = getattr(candidates[0], "content", None)
            parts = getattr(content, "parts", None) or []

            for part in parts:
                part_text = getattr(part, "text", None)
                if not part_text:
                    continue

                is_thought = bool(getattr(part, "thought", False))
                if is_thought:
                    thought_chunks.append(part_text)
                    yield format_sse("thought", SseChunkPayload(text=part_text))
                else:
                    answer_chunks.append(part_text)
                    yield format_sse("answer", SseChunkPayload(text=part_text))

        full_answer = "".join(answer_chunks).strip()
        full_thought = "".join(thought_chunks).strip() or None

        if full_answer and conv_id:
            await asyncio.to_thread(
                _db_insert_message,
                conv_id,
                "model",
                full_answer,
                full_thought,
                target_model,
            )

        if not await http_request.is_disconnected():
            yield format_sse(
                "done",
                SseChunkPayload(text="[DONE]", conversation_id=conv_id),
            )

    except asyncio.CancelledError:
        full_answer = "".join(answer_chunks).strip()
        if full_answer and conv_id:
            await asyncio.to_thread(
                _db_insert_message,
                conv_id,
                "model",
                full_answer,
                "".join(thought_chunks).strip() or None,
                target_model,
            )
        return
    except errors.APIError as api_err:
        status_code = getattr(api_err, "code", 500) or 500
        err_msg = (
            "Gemini API rate limit hit hui hai."
            if status_code == 429
            else f"Gemini API error: {api_err.message}"
        )
        yield format_sse("error", SseChunkPayload(code=status_code, message=err_msg))
    except Exception as exc:
        yield format_sse(
            "error",
            SseChunkPayload(code=500, message=f"Internal server error: {str(exc)}"),
        )


# --- Endpoints ---

@app.get("/health")
async def health_check():
    return {"status": "ok", "active_model": DEFAULT_MODEL_NAME}


@app.post("/chat/stream")
async def chat_stream(
    request: Request,
    body: ChatStreamRequest,
    x_firebase_appcheck: Optional[str] = Header(default=None),
    authorization: Optional[str] = Header(default=None),
):
    if REQUIRE_APP_CHECK and not x_firebase_appcheck:
        raise HTTPException(status_code=401, detail="Missing Firebase App Check token")

    return StreamingResponse(
        generate_gemini_sse(request, body),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache, no-transform",
            "Connection": "keep-alive",
            "X-Accel-Buffering": "no",
        },
    )


@app.get("/conversations", response_model=ConversationListResponse)
async def list_conversations(
    limit: int = Query(default=30, ge=1, le=100),
    offset: int = Query(default=0, ge=0),
    x_firebase_appcheck: Optional[str] = Header(default=None),
):
    if REQUIRE_APP_CHECK and not x_firebase_appcheck:
        raise HTTPException(status_code=401, detail="Missing Firebase App Check token")

    rows = await asyncio.to_thread(_db_list_conversations, limit, offset)
    return ConversationListResponse(conversations=rows)


@app.get("/conversations/{conversation_id}/messages", response_model=MessageListResponse)
async def get_conversation_messages(
    conversation_id: str,
    limit: int = Query(default=100, ge=1, le=500),
    x_firebase_appcheck: Optional[str] = Header(default=None),
):
    if REQUIRE_APP_CHECK and not x_firebase_appcheck:
        raise HTTPException(status_code=401, detail="Missing Firebase App Check token")

    rows = await asyncio.to_thread(_db_get_conversation_messages, conversation_id, limit)
    return MessageListResponse(conversation_id=conversation_id, messages=rows)


@app.delete("/conversations/{conversation_id}")
async def delete_conversation(
    conversation_id: str,
    x_firebase_appcheck: Optional[str] = Header(default=None),
):
    if REQUIRE_APP_CHECK and not x_firebase_appcheck:
        raise HTTPException(status_code=401, detail="Missing Firebase App Check token")

    await asyncio.to_thread(_db_delete_conversation, conversation_id)
    return {"status": "deleted", "conversation_id": conversation_id}
