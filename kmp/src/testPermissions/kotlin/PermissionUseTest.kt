package example.review.permissions

import android.content.ContentProvider
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import com.jdcr.jdcrbase.app.JdcrAppUtils
import com.jdcr.jdcrpermission.PermissionStatus
import com.jdcr.jdcrpermission.util.JdcrPermissionLog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PermissionUseTest {
    @Test fun freshAppCanQueryWithoutInitializingAnotherSdk() {
        val owner = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            assertEquals(PermissionStatus.NOT_REQUESTED, runBlocking { cameraStatus(owner.get()) })
        } finally {
            owner.destroy()
        }
    }

    @Test fun startupInstallsContextAndPreservesHostCrashHandler() {
        val app = RuntimeEnvironment.getApplication()
        val handler = Thread.getDefaultUncaughtExceptionHandler()
        // 本地测试需要按合并清单显式启动 Provider。
        val info = checkNotNull(app.packageManager.resolveContentProvider(
            app.packageName + ".androidx-startup", PackageManager.GET_META_DATA,
        ))
        val provider = Class.forName(info.name).asSubclass(ContentProvider::class.java)
            .getDeclaredConstructor().newInstance()
        provider.attachInfo(app, info)
        assertSame(app, JdcrAppUtils.getAppContext())
        JdcrPermissionLog.i("权限查询结束")
        assertSame(handler, Thread.getDefaultUncaughtExceptionHandler())
    }
}
