package com.example.foxy.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.File

/**
 * Quản lý bật/tắt Định vị Trắng Đỏ (Shader Chams) qua Shizuku.
 * - Tự động lắng nghe kết quả cấp quyền Shizuku để kích hoạt ngay sau khi người dùng bấm "Cho phép mọi lúc".
 * - Bật: giải nén 2 file từ assets/shader_chams/ ra staging rồi nhờ Shizuku chép vào Android/data/<gamePkg>/...
 * - Tắt: nhờ Shizuku xóa shaders.Painxdev~3D và khôi phục fileinfo gốc.
 */
object ShaderChamsManager {

    private const val SHIZUKU_REQ_CODE = 4091
    private const val ASSET_DIR = "shader_chams"
    private const val PREF_NAME = "foxy_shader_chams"
    private const val KEY_ACTIVE_PKG = "active_pkg"

    sealed class ActionResult {
        data object Success : ActionResult()
        data class NeedsPermission(val message: String) : ActionResult()
        data class Error(val message: String) : ActionResult()
    }

    fun isShizukuReady(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasShizukuPermission(): Boolean = runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /**
     * Xin quyền Shizuku và chờ người dùng bấm Cho phép / Từ chối (tối đa 30s).
     */
    suspend fun requestPermissionAndWait(): Boolean {
        if (hasShizukuPermission()) return true
        val deferred = CompletableDeferred<Boolean>()
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode == SHIZUKU_REQ_CODE) {
                    Shizuku.removeRequestPermissionResultListener(this)
                    deferred.complete(grantResult == PackageManager.PERMISSION_GRANTED)
                }
            }
        }
        return try {
            Shizuku.addRequestPermissionResultListener(listener)
            Shizuku.requestPermission(SHIZUKU_REQ_CODE)
            withTimeoutOrNull(30_000L) { deferred.await() } ?: hasShizukuPermission()
        } catch (_: Exception) {
            false
        } finally {
            runCatching { Shizuku.removeRequestPermissionResultListener(listener) }
        }
    }

    suspend fun enable(context: Context, gamePkg: String): ActionResult = withContext(Dispatchers.IO) {
        if (!isShizukuReady()) {
            return@withContext ActionResult.Error("Chưa bật Shizuku trên máy (hãy mở và kích hoạt Shizuku trước)")
        }
        if (!hasShizukuPermission()) {
            val granted = requestPermissionAndWait()
            if (!granted) {
                return@withContext ActionResult.NeedsPermission("Chưa được cấp quyền Shizuku")
            }
        }

        val stagingDir = prepareStaging(context)
            ?: return@withContext ActionResult.Error("Không đọc được file shader trong assets")
        val backupDir = File(context.getExternalFilesDir(null), "shader_backup/$gamePkg").apply { mkdirs() }

        val (res, err) = withUserService(context) { svc ->
            svc.applyShaderChams(stagingDir.absolutePath, backupDir.absolutePath, gamePkg)
        }

        when {
            err != null -> ActionResult.Error("Lỗi Shizuku: $err")
            res == null -> ActionResult.Error("Không kết nối được dịch vụ Shizuku (timeout)")
            res == "OK" -> {
                context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit().putString(KEY_ACTIVE_PKG, gamePkg).apply()
                ActionResult.Success
            }
            res.startsWith("ERR:") -> ActionResult.Error(res.removePrefix("ERR:"))
            else -> ActionResult.Error(res)
        }
    }

    suspend fun disable(context: Context, gamePkg: String? = null): ActionResult = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val pkg = gamePkg ?: prefs.getString(KEY_ACTIVE_PKG, null) ?: "com.dts.freefireth"
        val backupDir = File(context.getExternalFilesDir(null), "shader_backup/$pkg")

        if (!isShizukuReady()) {
            return@withContext ActionResult.Error("Cần bật Shizuku để khôi phục file gốc")
        }
        if (!hasShizukuPermission()) {
            val granted = requestPermissionAndWait()
            if (!granted) {
                return@withContext ActionResult.Error("Chưa được cấp quyền Shizuku")
            }
        }

        val (res, err) = withUserService(context) { svc ->
            svc.restoreShaderChams(backupDir.absolutePath, pkg)
        }

        when {
            err != null -> ActionResult.Error("Lỗi Shizuku: $err")
            res == null -> ActionResult.Error("Không kết nối được dịch vụ Shizuku (timeout)")
            res == "OK" -> {
                prefs.edit().remove(KEY_ACTIVE_PKG).apply()
                ActionResult.Success
            }
            res.startsWith("ERR:") -> ActionResult.Error(res.removePrefix("ERR:"))
            else -> ActionResult.Error(res)
        }
    }

    private fun prepareStaging(context: Context): File? {
        return try {
            val dir = File(context.getExternalFilesDir(null), "shader_chams_staging")
            if (!dir.exists()) dir.mkdirs()
            for (name in listOf("fileinfo", "shaders.Painxdev~3D")) {
                val outFile = File(dir, name)
                context.assets.open("$ASSET_DIR/$name").use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            dir
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun <T> withUserService(
        context: Context,
        block: (IShizukuFileService) -> T,
    ): Pair<T?, String?> {
        val deferred = CompletableDeferred<IShizukuFileService?>()
        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShizukuFileService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_file")
            .debuggable(false)
            .version(1)

        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val iface = service?.let { IShizukuFileService.Stub.asInterface(it) }
                deferred.complete(iface)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                if (!deferred.isCompleted) deferred.complete(null)
            }
        }

        return try {
            Shizuku.bindUserService(args, conn)
            val svc = withTimeoutOrNull(12_000L) { deferred.await() } ?: return null to null
            try {
                block(svc) to null
            } finally {
                runCatching { Shizuku.unbindUserService(args, conn, true) }
            }
        } catch (e: Exception) {
            null to (e.message ?: e.javaClass.simpleName)
        }
    }
}
