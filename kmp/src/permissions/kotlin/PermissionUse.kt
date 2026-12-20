package example.review.permissions

import androidx.activity.ComponentActivity
import com.jdcr.jdcrpermission.Permission
import com.jdcr.jdcrpermission.PermissionClient

suspend fun cameraStatus(activity: ComponentActivity) =
    PermissionClient(activity).status(Permission.CAMERA)
