package com.example.foxy.shizuku

import java.io.File
import kotlin.system.exitProcess

/**
 * Chạy trong tiến trình UserService của Shizuku (uid=2000 / shell)
 * để đọc/ghi trực tiếp vào /storage/emulated/0/Android/data/<gamePkg>/...
 */
class ShizukuFileService : IShizukuFileService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun applyShaderChams(stagingDir: String, backupDir: String, gamePkg: String): String {
        return try {
            val pkgRoot = File("/storage/emulated/0/Android/data/$gamePkg")
            if (!pkgRoot.exists()) {
                return "ERR:Không thấy thư mục data của $gamePkg (hãy mở game 1 lần trước)"
            }
            val targetAndroidDir = File(pkgRoot, "files/contentcache/Optional/android")
            if (!targetAndroidDir.exists()) targetAndroidDir.mkdirs()

            val srcFileInfo = File(stagingDir, "fileinfo")
            val srcShader = File(stagingDir, "shaders.Painxdev~3D")
            if (!srcFileInfo.exists() || !srcShader.exists()) {
                return "ERR:Thiếu file shader nguồn trong staging"
            }

            val backupRoot = File(backupDir)
            if (!backupRoot.exists()) backupRoot.mkdirs()

            val dstFileInfo = File(targetAndroidDir, "fileinfo")
            val backupFileInfo = File(backupRoot, "fileinfo")
            if (dstFileInfo.exists() && !backupFileInfo.exists()) {
                dstFileInfo.copyTo(backupFileInfo, overwrite = true)
            }

            val bundleDir = File(targetAndroidDir, "gameassetbundles")
            if (!bundleDir.exists()) bundleDir.mkdirs()

            val dstShader = File(bundleDir, "shaders.Painxdev~3D")
            srcFileInfo.copyTo(dstFileInfo, overwrite = true)
            srcShader.copyTo(dstShader, overwrite = true)
            "OK"
        } catch (e: Exception) {
            "ERR:${e.message ?: e.javaClass.simpleName}"
        }
    }

    override fun restoreShaderChams(backupDir: String, gamePkg: String): String {
        return try {
            val targetAndroidDir = File("/storage/emulated/0/Android/data/$gamePkg/files/contentcache/Optional/android")
            val dstShader = File(targetAndroidDir, "gameassetbundles/shaders.Painxdev~3D")
            if (dstShader.exists()) {
                dstShader.delete()
            }

            val backupFileInfo = File(backupDir, "fileinfo")
            val dstFileInfo = File(targetAndroidDir, "fileinfo")
            if (backupFileInfo.exists()) {
                if (targetAndroidDir.exists()) {
                    backupFileInfo.copyTo(dstFileInfo, overwrite = true)
                }
                backupFileInfo.delete()
            }
            "OK"
        } catch (e: Exception) {
            "ERR:${e.message ?: e.javaClass.simpleName}"
        }
    }
}
