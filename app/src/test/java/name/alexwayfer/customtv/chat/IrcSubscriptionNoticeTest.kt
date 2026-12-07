package name.alexwayfer.customtv.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IrcSubscriptionNoticeTest {
    @Test
    fun parseUserNoticeExtractsSubscribedUserIdForDirectAndGiftSubscriptions() {
        val directSub = IrcMessageParser.parseUserNotice(
            ircTags(
                "msg-id=resub",
                "room-id=100",
                "user-id=42",
                "login=viewer",
                "display-name=Viewer",
                """system-msg=Viewer\ssubscribed\sat\sTier\s1.""",
            ) + ":tmi.twitch.tv USERNOTICE #channel :PogChamp",
        )!!
        val giftSub = IrcMessageParser.parseUserNotice(
            ircTags(
                "msg-id=subgift",
                "room-id=100",
                "user-id=99",
                "login=gifter",
                "display-name=Gifter",
                "msg-param-recipient-id=42",
                """system-msg=Gifter\sgifted\sa\sTier\s1\ssub\sto\sViewer!""",
            ) + ":tmi.twitch.tv USERNOTICE #channel",
        )!!
        val anonGiftSub = IrcMessageParser.parseUserNotice(
            ircTags(
                "msg-id=anonsubgift",
                "room-id=100",
                "msg-param-recipient-id=42",
                """system-msg=An\sanonymous\suser\sgifted\sa\sTier\s1\ssub\sto\sViewer!""",
            ) + ":tmi.twitch.tv USERNOTICE #channel",
        )!!
        val mysteryGiftHeader = IrcMessageParser.parseUserNotice(
            ircTags(
                "msg-id=submysterygift",
                "room-id=100",
                "user-id=42",
                "login=gifter",
                "msg-param-mass-gift-count=5",
                """system-msg=Gifter\sis\sgifting\s5\sTier\s1\sSubs!""",
            ) + ":tmi.twitch.tv USERNOTICE #channel",
        )!!

        assertEquals("42", directSub.subscribedUserId)
        assertEquals("42", giftSub.subscribedUserId)
        assertEquals("42", anonGiftSub.subscribedUserId)
        assertEquals(ChatEventKind.Subscription, anonGiftSub.eventKind)
        assertNull(mysteryGiftHeader.subscribedUserId)
    }

    @Test
    fun parseUserNoticeIgnoresSubscriptionFromForeignSharedChatRoom() {
        val foreignShared = IrcMessageParser.parseUserNotice(
            ircTags(
                "msg-id=sharedchatnotice",
                "source-msg-id=subgift",
                "room-id=100",
                "source-room-id=200",
                "msg-param-recipient-id=42",
                """system-msg=Gifter\sgifted\sa\sTier\s1\ssub\sto\sViewer!""",
            ) + ":tmi.twitch.tv USERNOTICE #channel",
        )!!
        val localShared = IrcMessageParser.parseUserNotice(
            ircTags(
                "msg-id=sharedchatnotice",
                "source-msg-id=extendsub",
                "room-id=100",
                "source-room-id=100",
                "user-id=42",
                """system-msg=Viewer\sextended\stheir\sTier\s1\ssubscription!""",
            ) + ":tmi.twitch.tv USERNOTICE #channel",
        )!!

        assertNull(foreignShared.subscribedUserId)
        assertEquals("42", localShared.subscribedUserId)
        assertEquals(ChatEventKind.Subscription, localShared.eventKind)
    }

    private fun ircTags(vararg tags: String) = tags.joinToString(";", prefix = "@", postfix = " ")
}
