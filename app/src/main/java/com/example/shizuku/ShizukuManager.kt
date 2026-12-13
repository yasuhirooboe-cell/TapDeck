package com.example.shizuku

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

data class EnvironmentDiagnosticsState(
    val hasNfcHardware: Boolean = false,
    val isNfcEnabled: Boolean = false,
    val isHceSupported: Boolean = false,
    val androidApiLevel: Int = Build.VERSION.SDK_INT,
    val androidVersionLabel: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val isAndroid15OrHigher: Boolean = Build.VERSION.SDK_INT >= 35,
    val isShizukuInstalled: Boolean = false,
    val isShizukuRunning: Boolean = false,
    val isShizukuAuthorized: Boolean = false,
    val isUserServiceBound: Boolean = false,
    val hasWriteSecureSettings: Boolean = false,
    val oemSupportSummary: String = "未診断",
    val dumpsysSummary: String = "Shizuku接続後にNFCスタック詳細を取得できます",
    val lastActionMessage: String? = null
)

class ShizukuManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(EnvironmentDiagnosticsState())
    val state: StateFlow<EnvironmentDiagnosticsState> = _state.asStateFlow()

    @Volatile
    private var userService: IShizukuNfcUserService? = null
    private var isBindingRequested = false

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        isBindingRequested = false
        _state.update {
            it.copy(
                isShizukuRunning = false,
                isUserServiceBound = false,
                lastActionMessage = "Shizukuサービスとの接続が切断されました"
            )
        }
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            _state.update {
                it.copy(
                    isShizukuAuthorized = granted,
                    lastActionMessage = if (granted) {
                        "Shizuku権限が許可されました"
                    } else {
                        "Shizuku権限が拒否されました"
                    }
                )
            }
            refreshStatus()
            if (granted) {
                bindUserService()
            }
        }
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            userService = IShizukuNfcUserService.Stub.asInterface(service)
            _state.update {
                it.copy(
                    isUserServiceBound = true,
                    lastActionMessage = "Shizuku特権UserServiceに接続しました"
                )
            }
            refreshPrivilegedDiagnostics()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            isBindingRequested = false
            _state.update { it.copy(isUserServiceBound = false) }
        }
    }

    fun registerListeners() {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun unregisterListeners() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
            unbindUserService()
        }
    }

    fun refreshStatus() {
        val pm = context.packageManager
        val hasNfc = pm.hasSystemFeature(PackageManager.FEATURE_NFC)
        val hasHce = pm.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)
        val nfcEnabled = runCatching {
            NfcAdapter.getDefaultAdapter(context)?.isEnabled == true
        }.getOrDefault(false)

        val shizukuInstalled = runCatching {
            pm.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)

        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val authorized = if (binderAlive) {
            runCatching {
                !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            false
        }

        val hasSecureSettings = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED

        _state.update {
            it.copy(
                hasNfcHardware = hasNfc,
                isNfcEnabled = nfcEnabled,
                isHceSupported = hasHce,
                isShizukuInstalled = shizukuInstalled,
                isShizukuRunning = binderAlive,
                isShizukuAuthorized = authorized,
                hasWriteSecureSettings = hasSecureSettings
            )
        }

        if (binderAlive && authorized && userService == null && !isBindingRequested) {
            bindUserService()
        }
    }

    fun requestShizukuPermission() {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            _state.update {
                it.copy(lastActionMessage = "Shizukuが起動していません。先にShizukuアプリでサービスを開始してください。")
            }
            return
        }
        if (Shizuku.isPreV11()) {
            _state.update {
                it.copy(lastActionMessage = "Shizuku v11以降が必要です")
            }
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            _state.update { it.copy(isShizukuAuthorized = true) }
            bindUserService()
        } else {
            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
        }
    }

    fun bindUserService() {
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return
        if (userService != null || isBindingRequested) return

        isBindingRequested = true
        runCatching {
            Shizuku.bindUserService(buildUserServiceArgs(), userServiceConnection)
        }.onFailure { error ->
            isBindingRequested = false
            _state.update {
                it.copy(lastActionMessage = "UserServiceバインド失敗: ${error.message}")
            }
        }
    }

    private fun unbindUserService() {
        if (userService == null && !isBindingRequested) return
        runCatching {
            Shizuku.unbindUserService(buildUserServiceArgs(), userServiceConnection, true)
        }
        userService = null
        isBindingRequested = false
    }

    fun grantWriteSecureSettings() {
        scope.launch {
            val svc = userService
            if (svc == null) {
                _state.update {
                    it.copy(lastActionMessage = "Shizuku UserServiceが未接続です。先に権限を許可してください。")
                }
                return@launch
            }
            val granted = runCatching {
                svc.grantPermission(context.packageName, Manifest.permission.WRITE_SECURE_SETTINGS)
            }.getOrDefault(false)
            refreshStatus()
            _state.update {
                it.copy(
                    lastActionMessage = if (granted) {
                        "WRITE_SECURE_SETTINGS 権限を付与しました"
                    } else {
                        "権限付与に失敗しました（Shizuku権限を確認してください）"
                    }
                )
            }
        }
    }

    fun refreshPrivilegedDiagnostics() {
        scope.launch {
            val svc = userService ?: return@launch
            val oem = runCatching { svc.probeHardwareAndOemSupport() }.getOrDefault("診断不可")
            val dumpsys = runCatching { svc.getNfcDumpsysSummary() }.getOrDefault("取得不可")
            _state.update {
                it.copy(
                    oemSupportSummary = oem,
                    dumpsysSummary = dumpsys
                )
            }
        }
    }

    fun applyFixedUid(uidHex: String, onResult: (String) -> Unit) {
        scope.launch {
            val svc = userService
            if (svc == null) {
                val msg = if (Build.VERSION.SDK_INT < 35) {
                    "Shizuku未接続（また固定UID拡張にはAndroid 15+が必要です）。標準HCEとして待機します。"
                } else {
                    "Shizukuが未接続です。Shizukuタブから接続・権限付与を行ってください。"
                }
                _state.update { it.copy(lastActionMessage = msg) }
                onResult(msg)
                return@launch
            }
            val result = runCatching { svc.applyFixedUid(uidHex) }
                .getOrElse { "ERR:${it.message}" }
            val readable = result.substringAfter(":")
            _state.update { it.copy(lastActionMessage = readable) }
            onResult(readable)
        }
    }

    fun clearFixedUid() {
        scope.launch {
            val svc = userService ?: return@launch
            val result = runCatching { svc.clearFixedUid() }.getOrDefault("OK:解除しました")
            _state.update { it.copy(lastActionMessage = result.substringAfter(":")) }
        }
    }

    private fun buildUserServiceArgs(): Shizuku.UserServiceArgs {
        return Shizuku.UserServiceArgs(
            ComponentName(context.packageName, ShizukuNfcUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_nfc")
            .tag("TapDeckNfcUserService")
            .version(1)
    }

    companion object {
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001
    }
}
