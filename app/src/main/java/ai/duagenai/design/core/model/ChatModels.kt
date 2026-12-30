package ai.duagenai.design.core.model

import android.os.Parcel
import android.os.Parcelable
import androidx.compose.foundation.layout.size

sealed interface Message {
    val text: String
    val time: String

    data class Agent(
        override val text: String,
        override val time: String,
    ) : Message

    data class User(
        override val text: String,
        override val time: String,
    ) : Message
}

/**
 * One message as the thread STORES it.
 *
 * The seed threads below are `Message` (a sealed type, pleasant to author); the
 * live list is a flat [SavedMessage] because it has to survive
 * `rememberSaveable`, which needs a single Bundle-storable shape rather than a
 * sealed hierarchy. [Message.toSaved] is the one-way bridge, so the seed and the
 * live list can never disagree about what a message is.
 *
 * It is `Parcelable` by hand rather than with `@Parcelize` so the file does not
 * depend on the kotlin-parcelize plugin being applied in the consuming module.
 *
 * [thinking] is Dua AI's streamed thought summary for this reply, shown in the
 * collapsed Thought card. It lives only while the app runs: it is not written
 * to the Parcel and the server does not store it. [answeredBy] is the same.
 */
data class SavedMessage(
    val who: String,
    val text: String,
    val time: String,
    val agentId: String? = null,
    val agentName: String? = null,
    val thinking: String = "",
    val serverId: String? = null,
    val audioPath: String? = null,
    val pinned: Boolean = false,
    val localId: String =
        java.util.UUID
            .randomUUID()
            .toString(),
    val answeredBy: AnsweredBy? = null,
    /** When it was sent, for the main chat's day headings; null when not known. */
    val sentAtMs: Long? = null,
) : Parcelable {
    override fun describeContents(): Int = 0

    override fun writeToParcel(
        dest: Parcel,
        flags: Int,
    ) {
        dest.writeString(who)
        dest.writeString(text)
        dest.writeString(time)
        dest.writeString(agentId)
        dest.writeString(agentName)
        dest.writeString(serverId)
        dest.writeString(audioPath)
        dest.writeInt(if (pinned) 1 else 0)
        dest.writeString(localId)
        dest.writeLong(sentAtMs ?: 0L)
    }

    companion object {
        const val AGENT = "agent"
        const val USER = "user"

        @JvmField
        val CREATOR: Parcelable.Creator<SavedMessage> =
            object : Parcelable.Creator<SavedMessage> {
                override fun createFromParcel(source: Parcel): SavedMessage =
                    SavedMessage(
                        who = source.readString().orEmpty(),
                        text = source.readString().orEmpty(),
                        time = source.readString().orEmpty(),
                        agentId = source.readString(),
                        agentName = source.readString(),
                        serverId = source.readString(),
                        audioPath = source.readString(),
                        pinned = source.readInt() == 1,
                        localId =
                            source.readString() ?: java.util.UUID
                                .randomUUID()
                                .toString(),
                        sentAtMs = source.readLong().takeIf { it > 0L },
                    )

                override fun newArray(size: Int): Array<SavedMessage?> = arrayOfNulls(size)
            }
    }
}

/**
 * What wrote a finished reply, as the server says it (Dua-Backend `answered_by`): [Normal] is one plain model
 * call, [Agent] an agent run, [SubAgents] several helpers whose results were merged. Null on [SavedMessage]
 * means the server did not say, and the chat then shows no label.
 */
sealed interface AnsweredBy {
    data object Normal : AnsweredBy

    data object Agent : AnsweredBy

    /** [names] of the helpers that finished; never empty. */
    data class SubAgents(
        val names: List<String>,
    ) : AnsweredBy
}
