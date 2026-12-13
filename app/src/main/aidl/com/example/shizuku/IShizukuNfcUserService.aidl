package com.example.shizuku;

interface IShizukuNfcUserService {
    void destroy() = 16777114;
    boolean grantPermission(String packageName, String permission) = 1;
    String getNfcDumpsysSummary() = 2;
    String probeHardwareAndOemSupport() = 3;
    String applyFixedUid(String uidHex) = 4;
    String clearFixedUid() = 5;
}
