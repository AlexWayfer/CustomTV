package name.alexwayfer.customtv.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPagesTest {
    @Test
    fun updatesOpenOnTheMainList() {
        assertEquals(SettingsPage.Main, settingsPageFor(SettingsScrollTarget.Updates))
    }

    @Test
    fun streamNotificationsOpenTheirOwnPage() {
        assertEquals(SettingsPage.Notifications, settingsPageFor(SettingsScrollTarget.Notifications))
    }

    @Test
    fun aiPortraitsOpenTheirOwnPage() {
        assertEquals(SettingsPage.ChatterPortraits, settingsPageFor(SettingsScrollTarget.ChatterPortraits))
    }

    @Test
    fun whisperSettingsOpenTheNotificationsPageAtTheirBlock() {
        assertEquals(SettingsPage.Notifications, settingsPageFor(SettingsScrollTarget.Whispers))
        assertTrue(settingsScrollsToBlock(SettingsScrollTarget.Whispers))
    }

    @Test
    fun updatesScrollTheMainListToTheirBlock() {
        assertTrue(settingsScrollsToBlock(SettingsScrollTarget.Updates))
    }

    @Test
    fun badgeSettingsOpenTheChatPageAtTheirBlock() {
        assertEquals(SettingsPage.Chat, settingsPageFor(SettingsScrollTarget.ChatBadges))
        assertTrue(settingsScrollsToBlock(SettingsScrollTarget.ChatBadges))
    }

    @Test
    fun aTargetThatIsAWholePageOpensItAtTheTop() {
        assertFalse(settingsScrollsToBlock(SettingsScrollTarget.Notifications))
        assertFalse(settingsScrollsToBlock(SettingsScrollTarget.ChatterPortraits))
        assertFalse(settingsScrollsToBlock(SettingsScrollTarget.HiddenCategories))
    }

    @Test
    fun backFromAHiddenCategoryReturnsToTheirPage() {
        assertEquals(SettingsPage.HiddenCategories, settingsPageFor(SettingsScrollTarget.HiddenCategories))
    }

    @Test
    fun settingsTappedAgainOnASubpageGoesBackToTheMainList() {
        assertEquals(SettingsReselect.BackToMain, settingsReselect(SettingsPage.Chat))
        assertEquals(SettingsReselect.BackToMain, settingsReselect(SettingsPage.Licenses))
    }

    @Test
    fun settingsTappedAgainOnTheMainListScrollsItToTheTop() {
        assertEquals(SettingsReselect.ScrollToTop, settingsReselect(SettingsPage.Main))
    }

    @Test
    fun backFromASubpageOpenedFromAPlayerSheetReturnsToThePlayer() {
        assertEquals(SettingsBack.Player, settingsBack(SettingsPage.ChatterPortraits, returnsToPlayer = true))
    }

    @Test
    fun backFromASubpageOpenedAnyOtherWayGoesToTheMainList() {
        assertEquals(SettingsBack.Main, settingsBack(SettingsPage.ChatterPortraits, returnsToPlayer = false))
        assertEquals(SettingsBack.Main, settingsBack(SettingsPage.Chat, returnsToPlayer = false))
    }

    @Test
    fun backFromTheMainListClosesTheSettings() {
        assertEquals(SettingsBack.Close, settingsBack(SettingsPage.Main, returnsToPlayer = false))
        assertEquals(SettingsBack.Close, settingsBack(SettingsPage.Main, returnsToPlayer = true))
    }

    @Test
    fun backFromChannelNotificationsReturnsToNotificationsEvenWhenOpenedFromPlayer() {
        assertEquals(
            SettingsBack.Notifications,
            settingsBack(SettingsPage.ChannelNotifications, returnsToPlayer = false),
        )
        assertEquals(
            SettingsBack.Notifications,
            settingsBack(SettingsPage.ChannelNotifications, returnsToPlayer = true),
        )
    }

    @Test
    fun channelNotificationsSlidesForwardFromNotificationsAndBackwardOnReturn() {
        assertTrue(settingsPageSlideForward(SettingsPage.Main, SettingsPage.Notifications))
        assertTrue(settingsPageSlideForward(SettingsPage.Notifications, SettingsPage.ChannelNotifications))
        assertFalse(settingsPageSlideForward(SettingsPage.ChannelNotifications, SettingsPage.Notifications))
        assertFalse(settingsPageSlideForward(SettingsPage.ChannelNotifications, SettingsPage.Main))
        assertFalse(settingsPageSlideForward(SettingsPage.Notifications, SettingsPage.Main))
    }
}
