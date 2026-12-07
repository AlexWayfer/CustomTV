package name.alexwayfer.customtv.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessageInsertTest {
    @Test
    fun emptyFieldInsertsMessageWithoutTrailingSpace() {
        assertEquals(
            EmoteInsertion("hello world", 11),
            textWithInsertedMessage("", 0, 0, "  hello world  ", maxLength = 500),
        )
    }

    @Test
    fun cursorAtEndSeparatesFromPrecedingWord() {
        assertEquals(
            EmoteInsertion("hi there", 8),
            textWithInsertedMessage("hi", 2, 2, "there", maxLength = 500),
        )
        assertEquals(
            EmoteInsertion("hi there", 8),
            textWithInsertedMessage("hi ", 3, 3, "there", maxLength = 500),
        )
    }

    @Test
    fun cursorBeforeFollowingTextKeepsWordsApartAndLandsAfterInsertedMessage() {
        assertEquals(
            EmoteInsertion("hello world", 5),
            textWithInsertedMessage("world", 0, 0, "hello", maxLength = 500),
        )
        assertEquals(
            EmoteInsertion("hello world", 5),
            textWithInsertedMessage(" world", 0, 0, "hello", maxLength = 500),
        )
        assertEquals(
            EmoteInsertion("foo bar baz", 7),
            textWithInsertedMessage("foo baz", 4, 4, "bar", maxLength = 500),
        )
    }

    @Test
    fun selectionIsReplaced() {
        assertEquals(
            EmoteInsertion("foo new baz", 7),
            textWithInsertedMessage("foo old baz", 4, 7, "new", maxLength = 500),
        )
    }

    @Test
    fun messageLongerThanRemainingRoomIsShortenedToFit() {
        assertEquals(
            EmoteInsertion("hello 123", 9),
            textWithInsertedMessage("hello", 5, 5, "123456789", maxLength = 9),
        )
        assertEquals(
            EmoteInsertion("123 world", 3),
            textWithInsertedMessage("world", 0, 0, "123456789", maxLength = 9),
        )
    }

    @Test
    fun shorteningDoesNotSplitSurrogatePair() {
        assertEquals(
            EmoteInsertion("a b", 3),
            textWithInsertedMessage("a", 1, 1, "b\uD83D\uDE00c", maxLength = 4),
        )
        assertEquals(
            EmoteInsertion("a b\uD83D\uDE00", 5),
            textWithInsertedMessage("a", 1, 1, "b\uD83D\uDE00c", maxLength = 5),
        )
    }

    @Test
    fun fullFieldOrBlankMessageInsertsNothing() {
        assertNull(textWithInsertedMessage("12345", 5, 5, "hi", maxLength = 5))
        assertNull(textWithInsertedMessage("1234", 4, 4, "hi", maxLength = 5))
        assertNull(textWithInsertedMessage("a\uD83D\uDE00", 3, 3, "\uD83D\uDE00", maxLength = 5))
        assertNull(textWithInsertedMessage("", 0, 0, "   ", maxLength = 500))
    }
}
