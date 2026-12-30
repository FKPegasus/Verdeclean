package com.example.shizuku;

interface IVerdeCleanUserService {
    /**
     * Código oficial de Shizuku para destruir de forma limpia el UserService.
     */
    void destroy() = 16777114;

    int getUid() = 1;
    String execShell(String command) = 2;
    String listDirectory(String path, int maxEntries, int maxDepth) = 3;
    boolean deletePath(String path) = 4;
    String listPackages(boolean includeSystem) = 5;
    String forceStopPackage(String packageName) = 6;
    String trimCaches() = 7;
    String setAppDisabled(String packageName, boolean disabled) = 8;
}
