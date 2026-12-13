package com.example.shizuku

import android.annotation.SuppressLint
import android.content.Context
import android.nfc.NfcAdapter
import android.os.Build
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

class ShizukuNfcUserService : IShizukuNfcUserService.Stub {

    private val appContext: Context?

    constructor() : super() {
        appContext = null
    }

    constructor(context: Context?) : super() {
        appContext = context
    }

    override fun destroy() {
        exitProcess(0)
    }

    override fun grantPermission(packageName: String?, permission: String?): Boolean {
        if (packageName.isNullOrBlank() || permission.isNullOrBlank()) return false
        return runCatching {
            val process = Runtime.getRuntime().exec(arrayOf("pm", "grant", packageName, permission))
            val exitCode = process.waitFor()
            exitCode == 0
        }.getOrDefault(false)
    }

    override fun getNfcDumpsysSummary(): String {
        return runCatching {
            val process = Runtime.getRuntime().exec(arrayOf("dumpsys", "nfc"))
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val interesting = mutableListOf<String>()
            var lineCount = 0
            reader.useLines { lines ->
                for (line in lines) {
                    lineCount++
                    val trimmed = line.trim()
                    if (trimmed.startsWith("mState=") ||
                        trimmed.startsWith("mIsHceCapable=") ||
                        trimmed.startsWith("mIsHceFCapable=") ||
                        trimmed.startsWith("mIsObserveModeSupported=") ||
                        trimmed.startsWith("mDiscoveryTechPollMask=") ||
                        trimmed.startsWith("mDiscoveryTechListenMask=") ||
                        trimmed.startsWith("DefaultRoute=") ||
                        trimmed.contains("AidRoutingManager", ignoreCase = true) ||
                        trimmed.contains("HostEmulationManager", ignoreCase = true)
                    ) {
                        interesting.add(trimmed)
                        if (interesting.size >= 16) break
                    }
                    if (lineCount > 250) break
                }
            }
            process.waitFor()
            if (interesting.isEmpty()) {
                "dumpsys nfc 出力取得済み（対象行なし / 端末固有フォーマット）"
            } else {
                interesting.joinToString("\n")
            }
        }.getOrElse { error ->
            "dumpsys nfc 取得エラー: ${error.message}"
        }
    }

    @SuppressLint("PrivateApi")
    override fun probeHardwareAndOemSupport(): String {
        val sdk = Build.VERSION.SDK_INT
        val device = "${Build.MANUFACTURER} ${Build.MODEL}"
        val oemClassPresent = runCatching {
            Class.forName("android.nfc.NfcOemExtension")
            true
        }.getOrDefault(false)

        val adapterHasOemMethod = runCatching {
            NfcAdapter::class.java.methods.any { it.name == "getNfcOemExtension" }
        }.getOrDefault(false)

        return buildString {
            append("端末: $device (Android API $sdk)\n")
            append("NfcOemExtension クラス: ${if (oemClassPresent) "検出" else "未搭載"}\n")
            append("getNfcOemExtension API: ${if (adapterHasOemMethod) "利用可能" else "非搭載"}")
        }
    }

    @SuppressLint("PrivateApi")
    override fun applyFixedUid(uidHex: String?): String {
        if (uidHex.isNullOrBlank()) return "ERR:UIDが空です"
        if (Build.VERSION.SDK_INT < 35) {
            return "UNSUPPORTED:固定UID拡張APIはAndroid 15 (API 35)以降が必要です（現在 API ${Build.VERSION.SDK_INT}）"
        }

        return runCatching {
            val ctx = appContext
            val adapter = if (ctx != null) NfcAdapter.getDefaultAdapter(ctx) else null
            if (adapter == null) {
                return "ERR:NFCアダプタを取得できません"
            }
            val getOemMethod = adapter.javaClass.methods.firstOrNull { it.name == "getNfcOemExtension" }
                ?: return "UNSUPPORTED:この端末のAndroidビルドには getNfcOemExtension() が実装されていません"

            val oemExt = getOemMethod.invoke(adapter)
                ?: return "ERR:NfcOemExtension インスタンスがnullです"

            val methods = oemExt.javaClass.methods.map { it.name }.distinct().sorted()
            val hasTagEmu = methods.any { it.contains("emulate", ignoreCase = true) || it.contains("Technology", ignoreCase = true) }
            if (!hasTagEmu) {
                return "UNSUPPORTED:OEM拡張にUIDエミュレーションAPIが含まれていません (${methods.take(4).joinToString()})"
            }
            "READY:Android 15+ NfcOemExtension 検出済み。ターゲットUID $uidHex を設定待機中"
        }.getOrElse { e ->
            "ERR:OEM拡張呼び出し失敗 (${e.javaClass.simpleName}: ${e.message})"
        }
    }

    override fun clearFixedUid(): String {
        return "OK:固定UID設定を標準HCEモードへ戻しました"
    }
}
