package name.alexwayfer.customtv.ui.watch.composer

import name.alexwayfer.customtv.ui.watch.ChatShareOffer
import name.alexwayfer.customtv.ui.watch.OneShotRequest

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import name.alexwayfer.customtv.chat.ChatMessage
import name.alexwayfer.customtv.chat.ChatModePlaque
import name.alexwayfer.customtv.chat.ChatNick
import name.alexwayfer.customtv.chat.ChatRoomModes
import name.alexwayfer.customtv.chat.ChatTimeouts
import name.alexwayfer.customtv.chat.OwnEmotes
import name.alexwayfer.customtv.chat.SevenTvEmote
import name.alexwayfer.customtv.data.ChatImageRetention
import name.alexwayfer.customtv.data.ChatSendResult
import name.alexwayfer.customtv.data.ChatSettings

internal typealias ChatMessageSender = suspend (message: String, replyParentId: String?) -> ChatSendResult

/** The channel whose chat the bar writes to. */
internal data class ChatInputChannel(
    val login: String,
    val broadcasterId: String?,
    val owner: ChatNick,
    val rules: List<String>?,
    val liveMessages: Flow<ChatMessage>,
    /** How tall a page opened in the browser from the chat is, so its sheet stops at the player. */
    val browserSheetHeightPx: () -> Int,
    val roomModes: ChatRoomModes,
    /** The chat modes the user can change, as the streamer or a moderator; null for a viewer. */
    val modeControl: ChatModeControl?,
    val timeouts: ChatTimeouts = ChatTimeouts(),
)

/** Who writes: the signed-in user; without one, [canSend] is false and the field offers Log in. */
internal data class ChatInputUser(
    val canSend: Boolean,
    val userId: String?,
    val login: String?,
    val displayName: String?,
    val accessToken: suspend () -> String?,
    val onLogIn: () -> Unit,
)

/** The third-party emotes the field completes and the picker shows. */
internal data class ChatInputEmotes(
    val sevenTvEnabled: Boolean,
    val bttvEnabled: Boolean,
    val ffzEnabled: Boolean,
    val sevenTv: Map<String, SevenTvEmote>,
    val bttv: Map<String, SevenTvEmote>,
    val ffz: Map<String, SevenTvEmote>,
    val completionWithoutColon: Boolean,
    /** The user's own 7TV and BTTV personal emotes. */
    val ownPersonal: OwnEmotes = OwnEmotes(),
)

/** What the user writes, what it answers, and what happens once it is sent. */
internal data class ChatCompose(
    val draft: TextFieldState,
    val emotes: ChatInputEmotes,
    val replyParentMessageId: String?,
    val replyFocusRequest: OneShotRequest<Unit>?,
    /** A nick that Mention in a message's menu puts into the draft. */
    val mentionRequest: OneShotRequest<String>?,
    /** Copied message text that Copy -> And paste puts into the draft. */
    val pasteRequest: OneShotRequest<String>?,
    /** Read only while a nick is typed or a command sent, so new chatters do not recompose the input. */
    val sessionChatters: () -> Map<String, String>,
    /** When each of [sessionChatters] last wrote, read with them to put the latest nicks first. */
    val chatterLastSpokeAt: () -> Map<String, Long>,
    /** What Send posts instead of a plain message, such as a watch streak; null for plain chat. */
    val shareOffer: ChatShareOffer?,
    val keepKeyboardAfterSend: Boolean,
    /** The history button and the Up and Down keys bring back [sentHistory]. */
    val historyEnabled: Boolean,
    /** The user's own messages in this chat, oldest first. */
    val sentHistory: List<ChatSentMessage>,
    /** A `/me` message in italics, or in the author's color, in the history plaque as in the chat. */
    val meMessageItalic: Boolean,
    val slowSendBlocked: Boolean,
    val onSent: () -> Unit,
    /** Opens the chatter card of a login typed after `/user`. */
    val onOpenChatterCard: (login: String) -> Unit,
    /** Opens the prediction in the channel points sheet for `/prediction`; null when the user has no such command. */
    val onOpenPrediction: (() -> Unit)?,
    /** Opens the poll creation sheet for `/poll`; null when the user has no such command. */
    val onOpenPoll: (() -> Unit)? = null,
    val imageRetention: ChatImageRetention = ChatImageRetention.ThreeDays,
)

/** The chat menu behind the field's end button: the chat settings and what changes them. */
internal data class ChatMenu(
    val settings: ChatSettings?,
    val onReadableColorsChange: (Boolean) -> Unit,
    val onTimestampsChange: (Boolean) -> Unit,
    val onTextSizeChange: (Int) -> Unit,
    val onSmoothChatScrollChange: (Boolean) -> Unit,
    val onRefreshEmotes: () -> Job,
    val onRefreshLabels: () -> Job,
    /** Opens the signed-in user's own chatter card; null when logged out. */
    val onOpenOwnProfile: (() -> Unit)?,
    /** The live chat a recap retells; null until the channel's ID is known. */
    val recap: ChatRecapSource?,
    val streamHide: StreamHideToggle,
    /** Opens the channel's gift subscription page; null when the channel has no subscriptions or in replayed chat. */
    val onGiftSubscribe: (() -> Unit)? = null,
    /** The Badges by the name row; Back from its settings returns to the stream. */
    val badgeSettings: BadgeSettingsShortcut? = null,
)

/** The chat menu's Hide stream switch: whether the stream is hidden, and what switching it does. */
internal class StreamHideToggle(val hidden: Boolean, val onChange: (Boolean) -> Unit)

/** The chat menu's Badges by the name row: the current [limit], and opening its settings. */
internal class BadgeSettingsShortcut(val limit: Int, val onOpen: () -> Unit)

/** The live chat a recap retells: its channel, the send times of the messages it shows, and the AI settings. */
internal class ChatRecapSource(
    val channelId: String,
    val channelName: String,
    /** Oldest first, read when the menu opens. */
    val messageTimes: () -> List<Long>,
    /** Opens Settings at the AI model and its API key; Back from them reopens the recap. */
    val onOpenSettings: () -> Unit,
    /** The recap's sheet is to open again, once the stream shows its content. */
    val reopen: OneShotRequest<Unit>? = null,
)

/** Where the bar sits, what it shows around the field, and what it tells the screen. */
internal data class ChatInputBarLook(
    /** The field sits in the narrow chat beside a full screen player. */
    val fullscreen: Boolean,
    /** The chat lies over the video, so the closed bar lets it show through. */
    val overVideo: Boolean,
    val plaques: List<ChatModePlaque>,
    val onFollow: () -> Unit,
    val onSubscribe: () -> Unit,
    /** The channel points button before the field; nothing in the free build. */
    val channelPoints: @Composable (visible: Boolean) -> Unit,
    val onComposerOpenChange: (Boolean) -> Unit,
    /** The emote picker's height while it takes the keyboard's place; 0 otherwise. */
    val onPickerPanelPx: (Int) -> Unit,
)
