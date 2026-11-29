package com.example.foxy.shizuku;

interface IShizukuFileService {
    void destroy();
    String applyShaderChams(String stagingDir, String backupDir, String gamePkg);
    String restoreShaderChams(String backupDir, String gamePkg);
}
