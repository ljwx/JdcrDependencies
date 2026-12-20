package example.review.permissions

import com.jdcr.jdcrlog.JdcrLog
import com.jdcr.jdcrpermission.Permission
import com.jdcr.jdcrpermission.PermissionClient
import com.jdcr.jdcrpermission.PermissionDecision
import kotlinx.coroutines.CancellationException

private val permissionLog = JdcrLog.logger("permission")

suspend fun requestCamera(client: PermissionClient): PermissionDecision {
    val result = try {
        client.request(Permission.CAMERA)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        permissionLog.e("相机权限申请异常 ${error::class.simpleName}")
        throw error
    }
    permissionLog.i("相机权限 ${result.before} → ${result.after}")
    return result
}
