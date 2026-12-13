package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CardColorPreset
import com.example.data.EmulationMode
import com.example.data.NdefContentType
import com.example.nfc.NdefType4Codec
import com.example.nfc.ScannedTagResult
import com.example.shizuku.EnvironmentDiagnosticsState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTapDeckColors
import com.example.ui.theme.toGradientPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanCreateScreen(
    diagnostics: EnvironmentDiagnosticsState,
    scannedTag: ScannedTagResult?,
    onClearScannedTag: () -> Unit,
    onSaveScannedCard: (String, String, CardColorPreset, EmulationMode, Boolean) -> Unit,
    onCreateManualCard: (
        title: String,
        subtitle: String,
        uidHex: String,
        mode: EmulationMode,
        ndefType: NdefContentType,
        ndefPayload: String,
        customAidHex: String,
        customResponseHex: String,
        color: CardColorPreset
    ) -> Unit,
    onCardCreatedNavigateWallet: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Scan, 1 = Manual Create

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.scan_title),
                style = MaterialTheme.typography.headlineMedium
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tab_mode_scan")
                ) {
                    Text("実機NFCスキャン")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tab_mode_manual")
                ) {
                    Text("手動 / NDEF作成")
                }
            }

            if (selectedTab == 0) {
                LiveNfcScannerSection(
                    diagnostics = diagnostics,
                    scannedTag = scannedTag,
                    onClearScannedTag = onClearScannedTag,
                    onSaveScannedCard = { title, sub, color, mode ->
                        onSaveScannedCard(title, sub, color, mode, true)
                        onCardCreatedNavigateWallet()
                    },
                    onSwitchToManual = { selectedTab = 1 }
                )
            } else {
                ManualCardCreatorSection(
                    onCreateCard = { title, sub, uid, mode, ndefType, payload, aid, resp, color ->
                        onCreateManualCard(title, sub, uid, mode, ndefType, payload, aid, resp, color)
                        onCardCreatedNavigateWallet()
                    }
                )
            }

            Spacer(Modifier.height(72.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveNfcScannerSection(
    diagnostics: EnvironmentDiagnosticsState,
    scannedTag: ScannedTagResult?,
    onClearScannedTag: () -> Unit,
    onSaveScannedCard: (String, String, CardColorPreset, EmulationMode) -> Unit,
    onSwitchToManual: () -> Unit
) {
    val context = LocalContext.current
    val extended = LocalTapDeckColors.current

    if (!diagnostics.hasNfcHardware) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = extended.warning
                    )
                    Text(
                        text = stringResource(R.string.scan_nfc_unsupported),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "エミュレータやNFC非搭載機では、手動/NDEF作成からカードを作成してウォレットUIやHCEプロファイル構成を確認できます。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onSwitchToManual,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("switch_to_manual_button")
                ) {
                    Text("手動 / NDEF作成へ切り替え")
                }
            }
        }
        return
    }

    if (!diagnostics.isNfcEnabled) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.scan_nfc_disabled),
                    style = MaterialTheme.typography.titleMedium
                )
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                        }
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.scan_open_settings))
                }
            }
        }
        return
    }

    if (scannedTag == null) {
        val infinite = rememberInfiniteTransition(label = "radar")
        val ringScale by infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar_scale"
        )
        val ringAlpha by infinite.animateFloat(
            initialValue = 0.7f,
            targetValue = 0.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar_alpha"
        )
        val primaryColor = MaterialTheme.colorScheme.primary

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().testTag("nfc_radar_waiting_card")
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(136.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = primaryColor.copy(alpha = ringAlpha),
                            radius = (size.minDimension / 2f) * ringScale,
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.16f),
                            radius = size.minDimension * 0.28f
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Nfc,
                        contentDescription = "NFCスキャン待機中",
                        tint = primaryColor,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.scan_ready_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.scan_ready_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        var title by remember(scannedTag.scannedAt) {
            mutableStateOf(
                when {
                    scannedTag.ndefPayload.isNotBlank() -> "NDEFタグ (${scannedTag.uidHex.take(5)})"
                    else -> "NFCタグ (${scannedTag.uidHex.take(8)})"
                }
            )
        }
        var subtitle by remember(scannedTag.scannedAt) { mutableStateOf("") }
        var colorPreset by remember(scannedTag.scannedAt) { mutableStateOf(CardColorPreset.MIDNIGHT_CYAN) }
        var emulationMode by remember(scannedTag.scannedAt) { mutableStateOf(scannedTag.recommendedMode) }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, extended.success.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "タグ検出完了",
                        style = MaterialTheme.typography.titleLarge,
                        color = extended.success
                    )
                    OutlinedButton(
                        onClick = onClearScannedTag,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("再スキャン")
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "UID (${scannedTag.uidLengthBytes}B): ${scannedTag.uidHex}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "規格: ${scannedTag.techList}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (scannedTag.atqaHex.isNotBlank() || scannedTag.sakHex.isNotBlank()) {
                            Text(
                                text = "ATQA: ${scannedTag.atqaHex}  •  SAK: ${scannedTag.sakHex}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp
                            )
                        }
                        if (scannedTag.ndefPayload.isNotBlank()) {
                            Text(
                                text = "NDEF (${scannedTag.ndefType.label}): ${scannedTag.ndefPayload}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (scannedTag.hasEncryptedWarning) {
                    Surface(
                        color = extended.warning.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = extended.warning,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "MIFARE Classic / FeliCa 等の暗号化セクタ自体は非Root環境では複製できません。UIDベースの認証確認には Shizuku 固定UIDモードを選択してください。",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("保存するカード名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("メモ / 設置場所") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("エミュレーション方式", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EmulationMode.entries.forEach { mode ->
                        FilterChip(
                            selected = emulationMode == mode,
                            onClick = { emulationMode = mode },
                            label = { Text(mode.badgeLabel) }
                        )
                    }
                }

                ColorPresetRow(selected = colorPreset, onSelect = { colorPreset = it })

                Button(
                    onClick = { onSaveScannedCard(title, subtitle, colorPreset, emulationMode) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("save_scanned_card_btn")
                ) {
                    Icon(Icons.Default.AddCard, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("ウォレットに保存して有効化")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualCardCreatorSection(
    onCreateCard: (
        title: String,
        subtitle: String,
        uidHex: String,
        mode: EmulationMode,
        ndefType: NdefContentType,
        ndefPayload: String,
        customAidHex: String,
        customResponseHex: String,
        color: CardColorPreset
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var uidHex by remember { mutableStateOf("04:A1:B2:C3:D4:E5:F6") }
    var mode by remember { mutableStateOf(EmulationMode.STANDARD_HCE_NDEF) }
    var ndefType by remember { mutableStateOf(NdefContentType.URI) }
    var ndefPayload by remember { mutableStateOf("https://tapdeck.local/checkin") }
    var customAidHex by remember { mutableStateOf("F05441504445434B") }
    var customResponseHex by remember { mutableStateOf("9000") }
    var colorPreset by remember { mutableStateOf(CardColorPreset.MIDNIGHT_CYAN) }

    val uidValid = NdefType4Codec.isValidHex(uidHex, minBytes = 4, maxBytes = 10)
    val aidValid = mode != EmulationMode.STANDARD_HCE_CUSTOM ||
        NdefType4Codec.isValidHex(customAidHex, minBytes = 5, maxBytes = 16)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("クイックテンプレート", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = false,
                onClick = {
                    title = "名刺 / Webリンク"
                    subtitle = "標準HCE NDEF"
                    mode = EmulationMode.STANDARD_HCE_NDEF
                    ndefType = NdefContentType.URI
                    ndefPayload = "https://github.com"
                    colorPreset = CardColorPreset.MIDNIGHT_CYAN
                },
                label = { Text("URL NDEFカード") },
                modifier = Modifier.testTag("preset_url_ndef")
            )
            FilterChip(
                selected = false,
                onClick = {
                    title = "入館IDカード"
                    subtitle = "固定UIDエミュレーション"
                    uidHex = "04:88:1F:2A:9C:10:80"
                    mode = EmulationMode.SHIZUKU_FIXED_UID
                    ndefType = NdefContentType.NONE
                    ndefPayload = ""
                    colorPreset = CardColorPreset.EMERALD_PULSE
                },
                label = { Text("Shizuku 固定UID") },
                modifier = Modifier.testTag("preset_shizuku_uid")
            )
            FilterChip(
                selected = false,
                onClick = {
                    title = "テストISO-DEP"
                    subtitle = "カスタムAPDU応答"
                    mode = EmulationMode.STANDARD_HCE_CUSTOM
                    customAidHex = "F05441504445434B"
                    customResponseHex = "CAFEBABE9000"
                    colorPreset = CardColorPreset.VIOLET_NEON
                },
                label = { Text("カスタムISO-DEP") },
                modifier = Modifier.testTag("preset_custom_apdu")
            )
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("カード名 *") },
            placeholder = { Text("例: オフィス入館証 / スマート名刺") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("manual_title_input")
        )

        OutlinedTextField(
            value = subtitle,
            onValueChange = { subtitle = it },
            label = { Text("用途メモ") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = uidHex,
            onValueChange = { uidHex = it },
            label = { Text("UID HEX (4 / 7 / 10バイト)") },
            isError = !uidValid,
            supportingText = if (!uidValid) {
                { Text("例: 04:A1:B2:C3 または 04:A1:B2:C3:D4:E5:F6") }
            } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("manual_uid_input")
        )

        Text("エミュレーション方式", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmulationMode.entries.forEach { item ->
                FilterChip(
                    selected = mode == item,
                    onClick = { mode = item },
                    label = { Text(item.badgeLabel) },
                    modifier = Modifier.testTag("manual_mode_${item.name.lowercase()}")
                )
            }
        }

        if (mode == EmulationMode.STANDARD_HCE_NDEF) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NdefContentType.entries.forEach { type ->
                    FilterChip(
                        selected = ndefType == type,
                        onClick = { ndefType = type },
                        label = { Text(type.label) }
                    )
                }
            }
            if (ndefType != NdefContentType.NONE) {
                OutlinedTextField(
                    value = ndefPayload,
                    onValueChange = { ndefPayload = it },
                    label = { Text("NDEFデータ") },
                    modifier = Modifier.fillMaxWidth().testTag("manual_ndef_input")
                )
            }
        } else if (mode == EmulationMode.STANDARD_HCE_CUSTOM) {
            OutlinedTextField(
                value = customAidHex,
                onValueChange = { customAidHex = it },
                label = { Text("カスタムAID (HEX 5〜16バイト)") },
                isError = !aidValid,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = customResponseHex,
                onValueChange = { customResponseHex = it },
                label = { Text("応答APDU (HEX)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        ColorPresetRow(selected = colorPreset, onSelect = { colorPreset = it })

        Button(
            onClick = {
                onCreateCard(
                    title.ifBlank { "カスタムNFCカード" },
                    subtitle,
                    uidHex,
                    mode,
                    ndefType,
                    ndefPayload,
                    customAidHex,
                    customResponseHex,
                    colorPreset
                )
            },
            enabled = uidValid && aidValid,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("manual_create_submit_btn")
        ) {
            Icon(Icons.Default.AddCard, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ウォレットに作成して有効化")
        }
    }
}

@Composable
private fun ColorPresetRow(
    selected: CardColorPreset,
    onSelect: (CardColorPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("カードカラー", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CardColorPreset.entries.forEach { preset ->
                val palette = preset.toGradientPalette()
                val isSelected = preset == selected
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(palette.start, palette.end)))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) palette.accent else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                        .clickable { onSelect(preset) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = preset.displayName,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
