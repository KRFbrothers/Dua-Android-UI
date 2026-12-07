# Dua AI — Complete Full-Stack Integration Package

Yeh folder live Gradle module `:app` nahi hai. Isse compile, lint, aur unit tests nahi chalte. Live app `app/src` mein hai.

Is package mein Dua AI ka Backend (Cloud Run FastAPI + Supabase) aur Android Jetpack Compose (Material 3 + Ktor SSE + Hilt) chat slice organized folder structure mein hai.

## Folder Structure

### 1. `backend/dua-ai-engine/` (Cloud Run + Supabase)
- `supabase_schema.sql` — Supabase SQL Editor mein run karne ke liye `conversations` aur `messages` tables.
- `main.py` — FastAPI server (`/chat/stream` SSE, `/conversations`, `/conversations/{id}/messages`, `/health`).
- `requirements.txt` — Python dependencies (`fastapi`, `uvicorn`, `google-genai`, `pydantic`, `supabase`).
- `Dockerfile` — Cloud Run deployment ke liye ready container config.
- `env.example` — Required environment variables (`GEMINI_API_KEY`, `MODEL_NAME`, `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`). Deploy se pehle isko `.env` ke naam se copy karein. File ka naam `env.example` is liye hai ke is repo ki gitignore aur agents check `.env.*` paths reject karti hain.

### 2. `android/` (Jetpack Compose Material 3 + Ktor SSE)
- `build_gradle_dependencies.kts` — `app/build.gradle.kts` mein add karne ke liye Ktor 3.x, Serialization, `BuildConfig.DUA_BACKEND_URL`, aur `compose-markdown` dependencies.
- `app/src/main/java/com/teamily/dua/data/remote/DuaStreamModels.kt` — Request/Response DTOs aur `DuaStreamEvent` sealed interface.
- `app/src/main/java/com/teamily/dua/data/repository/DuaChatRepository.kt` — Production Ktor SSE streaming aur history CRUD repository.
- `app/src/main/java/ai/duagenai/design/di/AppModule.kt` — Hilt dependency injection module.
- `app/src/main/java/ai/duagenai/design/model/ChatUiModels.kt` — `ChatUiMessage` aur `ThinkingLevel` (`LOW`, `MEDIUM`, `HIGH`).
- `app/src/main/java/ai/duagenai/design/viewmodel/DuaChatViewModel.kt` — Complete `StateFlow` ViewModel (streaming, cancellation, retry, history load/delete).
- `app/src/main/java/ai/duagenai/design/components/chatbar.kt` — Consolidated floating capsule composer (`Think: Low/Medium/High` pill + animated `Send`/`Stop` button).
- `app/src/main/java/ai/duagenai/design/components/DuaErrorBanner.kt` — Animated Material 3 error & retry banner.
- `app/src/main/java/ai/duagenai/design/screens/DuaMessageComponents.kt` — Collapsible `ThoughtAccordionCard` aur safe streaming Markdown answer bubble.
- `app/src/main/java/ai/duagenai/design/screens/DuaHistoryDrawer.kt` — Material 3 `ModalNavigationDrawer` for recent chats.
- `app/src/main/java/ai/duagenai/design/screens/DuaChatScreen.kt` — Complete end-to-end wired chat screen.

## Quick Start

1. **Supabase Setup:** `backend/dua-ai-engine/supabase_schema.sql` ko Supabase SQL Editor mein execute karein.
2. **Cloud Run Deploy:**
   ```bash
   cd backend/dua-ai-engine
   gcloud run deploy dua-ai-engine \
     --source . \
     --region asia-south1 \
     --allow-unauthenticated \
     --timeout 300 \
     --set-env-vars="GEMINI_API_KEY=YOUR_KEY,MODEL_NAME=gemini-3.8-flash,SUPABASE_URL=YOUR_URL,SUPABASE_SERVICE_ROLE_KEY=YOUR_SERVICE_ROLE_KEY"
   ```
   *(Model switch karne ke liye sirf `MODEL_NAME=gemini-4-argon` update karein.)*
3. **Android App:** `android/app/src/main/java/...` files ko apne `teamily-android-ui` project mein copy karein, `build_gradle_dependencies.kts` ke dependencies aur `DUA_BACKEND_URL` add karein, aur `DuaChatScreen` ko navigation mein wire karein.
