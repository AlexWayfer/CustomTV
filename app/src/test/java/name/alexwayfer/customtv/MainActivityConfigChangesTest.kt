package name.alexwayfer.customtv

import android.app.Application
import android.content.ComponentName
import android.content.pm.ActivityInfo
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MainActivityConfigChangesTest {
    @Test
    fun mainActivityHandlesAssetPathOverlayChangesWithoutRecreating() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0)

        assertNotEquals(0, info.configChanges and ActivityInfo.CONFIG_ASSETS_PATHS)
    }
}
