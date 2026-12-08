package name.alexwayfer.customtv.diagnostics

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DiagnosticsCrashTest {
    @Test
    fun `uncaught wrapped OOM reserves a heap dump before recording the crash journal`() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val reservation = File(application.noBackupFilesDir, "diagnostic-heap/pending.txt")
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        var reservedBeforeJournal = false
        var forwarded: Throwable? = null
        try {
            Thread.setDefaultUncaughtExceptionHandler { _, error -> forwarded = error }
            Diagnostics.start(application)
            val crash = object : RuntimeException("JNI uncaught exception", OutOfMemoryError("Java heap space")) {
                override fun getStackTrace(): Array<StackTraceElement> {
                    reservedBeforeJournal = reservation.exists()
                    return super.getStackTrace()
                }
            }

            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), crash)

            assertTrue("Expected heap reservation before crash journal assembly", reservedBeforeJournal)
            assertTrue(reservation.exists())
            assertEquals(1, DiagnosticJournal.eventsToSend(application).size)
            assertEquals(crash, forwarded)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
        }
    }
}
