package name.alexwayfer.customtv.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatModeActionsTest {
    @Test
    fun giftSubscribePageNormalizesLoginAndAddsGiftQuery() {
        assertEquals(
            "https://www.twitch.tv/subs/lirik?gift=true",
            twitchGiftSubscribePage(" #Lirik "),
        )
    }

    @Test
    fun giftSubscribeActionRequiresSignInWhenLoggedOut() {
        assertEquals(
            TwitchPlaqueAction.LogIn,
            giftSubscribeAction(signedIn = false, channelLogin = "lirik"),
        )
    }

    @Test
    fun giftSubscribeActionOpensGiftUrlWhenSignedIn() {
        assertEquals(
            TwitchPlaqueAction.Open("https://www.twitch.tv/subs/lirik?gift=true"),
            giftSubscribeAction(signedIn = true, channelLogin = "lirik"),
        )
    }
}
