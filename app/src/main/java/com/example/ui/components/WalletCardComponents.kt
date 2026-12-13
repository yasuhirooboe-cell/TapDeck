package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contactless
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CardColorPreset
import com.example.data.EmulationMode
import com.example.data.NdefContentType
import com.example.data.NfcCardEntity
import com.example.nfc.NdefType4Codec
import com.example.shizuku.EnvironmentDiagnosticsState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTapDeckColors
import com.example.ui.theme.toGradientPalette

@Composable
fun EnvironmentStatusStrip(
    diagnostics: EnvironmentDiagnosticsState,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalTapDeckColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusPill(
            label = when {
                !diagnostics.hasNfcHardware -> "NFC非搭載"
                diagnostics.isNfcEnabled -> "NFC 有効"
                else -> "NFC オフ"
            },
            isPositive = diagnostics.isNfcEnabled,
            isWarning = diagnostics.hasNfcHardware && !diagnostics.isNfcEnabled,
            onClick = onOpenDiagnostics,
            modifier = Modifier.testTag("status_pill_nfc")
        )
        StatusPill(
            label = when {
                diagnostics.isShizukuAuthorized && diagnostics.isUserServiceBound -> "Shizuku 接続済"
                diagnostics.isShizukuRunning -> "Shizuku 未許可"
                diagnostics.isShizukuInstalled -> "Shizuku 停止"
                else -> "Shizuku 未導入"
            },
            isPositive = diagnostics.isShizukuAuthorized && diagnostics.isUserServiceBound,
            isWarning = diagnostics.isShizukuRunning && !diagnostics.isShizukuAuthorized,
            onClick = onOpenDiagnostics,
            modifier = Modifier.testTag("status_pill_shizuku")
        )
        StatusPill(
            label = if (diagnostics.isAndroid15OrHigher) "API ${diagnostics.androidApiLevel}" else "標準HCE",
            isPositive = diagnostics.isHceSupported,
            isWarning = false,
            onClick = onOpenDiagnostics,
            modifier = Modifier.weight(1f, fill = false).testTag("status_pill_api")
        )
    }
}

@Composable
private fun StatusPill(
    label: String,
    isPositive: Boolean,
    isWarning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = LocalTapDeckColors.current
    val dotColor = when {
        isPositive -> extended.success
        isWarning -> extended.warning
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ActiveWalletHeroCard(
    card: NfcCardEntity,
    onEditClick: () -> Unit,
    onDeactivateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = card.colorPreset.toGradientPalette()
    val infiniteTransition = rememberInfiniteTransition(label = "nfc_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(palette.start, palette.end)
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.9f),
                        palette.accent.copy(alpha = 0.25f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .testTag("active_wallet_hero_card")
    ) {
        // Subtle glowing NFC rings in top-right background
        Canvas(
            modifier = Modifier
                .matchParentSize()
        ) {
            val center = Offset(size.width * 0.86f, size.height * 0.28f)
            drawCircle(
                color = palette.accent.copy(alpha = pulseAlpha),
                radius = 48.dp.toPx() * pulseScale,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.14f),
                radius = 72.dp.toPx(),
                center = center
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = palette.accent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Contactless,
                            contentDescription = "アクティブ発信中",
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "発信待機中 • ${card.emulationMode.badgeLabel}",
                            color = palette.content,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp)
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Default.Nfc,
                    contentDescription = "NFCアイコン",
                    tint = palette.content.copy(alpha = 0.8f),
                    modifier = Modifier.size(26.dp)
                )
            }

            // EMV-style chip + Card Name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SmartCardChip(accent = palette.accent)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = card.title,
                        color = palette.content,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (card.subtitle.isNotBlank()) {
                        Text(
                            text = card.subtitle,
                            color = palette.content.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // UID and Payload display
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "UID  ${card.uidHex}",
                    color = palette.accent,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val summaryLine = when (card.emulationMode) {
                    EmulationMode.STANDARD_HCE_NDEF -> {
                        val payloadPreview = card.ndefPayload.ifBlank { "デフォルトNDEFテキスト" }
                        "NDEF (${card.ndefType.label}): $payloadPreview"
                    }
                    EmulationMode.STANDARD_HCE_CUSTOM -> "AID: ${card.customAidHex}  •  RESP: ${card.customResponseHex}"
                    EmulationMode.SHIZUKU_FIXED_UID -> "Tech: ${card.techList} (Shizuku固定UID)"
                }
                Text(
                    text = summaryLine,
                    color = palette.content.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDeactivateClick,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("deactivate_active_card_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.content),
                    border = BorderStroke(1.dp, palette.content.copy(alpha = 0.35f))
                ) {
                    Icon(
                        imageVector = Icons.Default.StopCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("待機停止")
                }

                Button(
                    onClick = onEditClick,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("edit_active_card_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color(0xFF06131F)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("詳細・編集")
                }
            }
        }
    }
}

@Composable
private fun SmartCardChip(accent: Color) {
    Canvas(modifier = Modifier.size(width = 42.dp, height = 30.dp)) {
        drawRoundRect(
            color = accent.copy(alpha = 0.25f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            size = size
        )
        drawRoundRect(
            color = accent.copy(alpha = 0.8f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            size = size,
            style = Stroke(width = 1.2.dp.toPx())
        )
        drawLine(
            color = accent.copy(alpha = 0.65f),
            start = Offset(size.width * 0.33f, 0f),
            end = Offset(size.width * 0.33f, size.height),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = accent.copy(alpha = 0.65f),
            start = Offset(size.width * 0.66f, 0f),
            end = Offset(size.width * 0.66f, size.height),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = accent.copy(alpha = 0.65f),
            start = Offset(0f, size.height * 0.5f),
            end = Offset(size.width, size.height * 0.5f),
            strokeWidth = 1.dp.toPx()
        )
    }
}

@Composable
fun WalletDeckCardItem(
    card: NfcCardEntity,
    onActivate: () -> Unit,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val palette = card.colorPreset.toGradientPalette()
    val scale by animateFloatAsState(
        targetValue = if (card.isActive) 1.0f else 0.985f,
        animationSpec = spring(dampingRatio = 0.7f),
        label = "card_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (card.isActive) palette.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        label = "card_border"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onActivate()
            }
            .testTag("wallet_card_item_${card.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (card.isActive) 6.dp else 2.dp,
        border = BorderStroke(if (card.isActive) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mini card swatch preview
            Box(
                modifier = Modifier
                    .size(width = 54.dp, height = 38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Brush.linearGradient(listOf(palette.start, palette.end)))
                    .border(1.dp, palette.accent.copy(alpha = 0.7f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (card.emulationMode == EmulationMode.SHIZUKU_FIXED_UID) {
                        Icons.Default.Security
                    } else {
                        Icons.Default.Contactless
                    },
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = palette.accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = card.emulationMode.badgeLabel,
                            color = if (MaterialTheme.colorScheme.background.red < 0.3f) {
                                palette.accent
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = card.uidHex,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val detailPreview = when {
                    card.ndefPayload.isNotBlank() -> card.ndefPayload
                    card.subtitle.isNotBlank() -> card.subtitle
                    else -> card.techList
                }
                Text(
                    text = detailPreview,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onOpenDetail,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("wallet_card_detail_btn_${card.id}")
            ) {
                Icon(
                    imageVector = if (card.isActive) Icons.Default.CheckCircle else Icons.Default.Edit,
                    contentDescription = "カード詳細を開く",
                    tint = if (card.isActive) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CardDetailBottomSheet(
    card: NfcCardEntity,
    onDismiss: () -> Unit,
    onSave: (NfcCardEntity) -> Unit,
    onDelete: (NfcCardEntity) -> Unit,
    onCopyUid: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(card.id) { mutableStateOf(card.title) }
    var subtitle by remember(card.id) { mutableStateOf(card.subtitle) }
    var uidHex by remember(card.id) { mutableStateOf(card.uidHex) }
    var emulationMode by remember(card.id) { mutableStateOf(card.emulationMode) }
    var ndefType by remember(card.id) { mutableStateOf(card.ndefType) }
    var ndefPayload by remember(card.id) { mutableStateOf(card.ndefPayload) }
    var customAidHex by remember(card.id) { mutableStateOf(card.customAidHex) }
    var customResponseHex by remember(card.id) { mutableStateOf(card.customResponseHex) }
    var colorPreset by remember(card.id) { mutableStateOf(card.colorPreset) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "カード詳細・設定",
                    style = MaterialTheme.typography.titleLarge
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Close, contentDescription = "閉じる")
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("カード名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("detail_title_input")
            )

            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = { Text("メモ / 用途") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uidHex,
                    onValueChange = { uidHex = it },
                    label = { Text("UID (HEX)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("detail_uid_input")
                )
                IconButton(
                    onClick = { onCopyUid(card.uidHex) },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("detail_copy_uid_btn")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "UIDをコピー")
                }
            }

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

            if (emulationMode == EmulationMode.STANDARD_HCE_NDEF) {
                Text("NDEFペイロード種別", style = MaterialTheme.typography.labelLarge)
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
                        label = { Text("NDEFデータ (URLまたはテキスト)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (emulationMode == EmulationMode.STANDARD_HCE_CUSTOM) {
                OutlinedTextField(
                    value = customAidHex,
                    onValueChange = { customAidHex = it },
                    label = { Text("カスタムAID (HEX 5〜16バイト)") },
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

            Text("カードカラー", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CardColorPreset.entries.forEach { preset ->
                    val p = preset.toGradientPalette()
                    val selected = preset == colorPreset
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(p.start, p.end)))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) p.accent else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { colorPreset = preset },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = preset.displayName,
                                tint = p.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (card.atqaHex.isNotBlank() || card.sakHex.isNotBlank() || card.rawDumpHex.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "技術情報: ${card.techList}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (card.atqaHex.isNotBlank() || card.sakHex.isNotBlank()) {
                            Text(
                                text = "ATQA: ${card.atqaHex.ifBlank { "--" }}   SAK: ${card.sakHex.ifBlank { "--" }}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp
                            )
                        }
                        if (card.rawDumpHex.isNotBlank()) {
                            Text(
                                text = "Raw: ${card.rawDumpHex}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextButton(
                    onClick = { onDelete(card) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("detail_delete_btn")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("削除")
                }

                Button(
                    onClick = {
                        onSave(
                            card.copy(
                                title = title.trim().ifBlank { card.title },
                                subtitle = subtitle.trim(),
                                uidHex = NdefType4Codec.normalizeUidHex(uidHex).ifBlank { card.uidHex },
                                emulationMode = emulationMode,
                                ndefType = ndefType,
                                ndefPayload = ndefPayload.trim(),
                                customAidHex = customAidHex.replace(Regex("[:\\s-]"), "").uppercase(),
                                customResponseHex = customResponseHex.replace(Regex("[:\\s-]"), "").uppercase(),
                                colorPreset = colorPreset
                            )
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("detail_save_btn")
                ) {
                    Text("変更を保存")
                }
            }
        }
    }
}
