package name.alexwayfer.customtv.chat

import androidx.compose.runtime.Composable
import name.alexwayfer.customtv.data.AppSettings

@Composable
internal fun rememberRepeatedChatMessages(
    channel: String,
    timelineJumpGeneration: Int,
    settings: AppSettings,
    moderates: Boolean,
): (List<ChatMessage>) -> List<ChatMessage> = IdentityChatMessages

private val IdentityChatMessages: (List<ChatMessage>) -> List<ChatMessage> = { it }
