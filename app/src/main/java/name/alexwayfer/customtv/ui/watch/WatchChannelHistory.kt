package name.alexwayfer.customtv.ui.watch

import android.net.Uri
import android.os.Bundle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import name.alexwayfer.customtv.ui.components.ChannelPreview

internal const val WATCH_CHANNEL_ROUTE =
    "watch/{channel}?name={name}&avatar={avatar}&id={id}&sub={sub}"

/** The arguments of [WATCH_CHANNEL_ROUTE]: the login, and the identity fields that [watchRoute] may leave out. */
internal val watchChannelArguments: List<NamedNavArgument> = listOf(
    navArgument("channel") { type = NavType.StringType },
    navArgument("name") {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
    navArgument("avatar") {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
    navArgument("id") {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
    navArgument("sub") {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
)

/** The route to [channel]'s stream, with the identity fields the opener already knows. */
internal fun watchRoute(channel: ChannelPreview): String {
    val query = listOfNotNull(
        channel.displayName?.takeIf { it.isNotBlank() }?.let { "name=" + Uri.encode(it) },
        channel.avatarUrl?.takeIf { it.isNotBlank() }?.let { "avatar=" + Uri.encode(it) },
        channel.id?.takeIf { it.isNotBlank() }?.let { "id=" + Uri.encode(it) },
        channel.canSubscribe?.let { "sub=$it" },
    )
    val route = "watch/" + Uri.encode(channel.login)
    return if (query.isEmpty()) route else query.joinToString("&", prefix = "$route?")
}

/** The stream's channel as [watchRoute] passed it. */
internal fun watchChannelPreview(arguments: Bundle?): ChannelPreview = ChannelPreview(
    login = arguments?.getString("channel").orEmpty(),
    displayName = arguments?.getString("name"),
    avatarUrl = arguments?.getString("avatar"),
    id = arguments?.getString("id"),
    canSubscribe = when (arguments?.getString("sub")) {
        "true" -> true
        "false" -> false
        else -> null
    },
)

internal fun watchBackReturnsToPreviousChannel(previousRoute: String?): Boolean =
    previousRoute == WATCH_CHANNEL_ROUTE

/** Closing the stream closes every channel it led to, such as a raid's target, not only the one on screen. */
internal fun NavController.closeWatchedChannels() {
    popBackStack("home", inclusive = false)
}
