package com.mkassis37.sehati

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.dp
import com.mkassis37.sehati.ui.theme.AppearanceSettings
import com.mkassis37.sehati.ui.theme.SehatiPalette
import com.mkassis37.sehati.ui.theme.ThemeMode

@Composable
internal fun AppearanceSettingsSection(
    settings: AppearanceSettings,
    onPaletteSelected: (SehatiPalette) -> Unit,
    onModeSelected: (ThemeMode) -> Unit,
    onReset: () -> Unit,
    onCustomColorsChanged: (AppearanceSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(sehatiText("المظهر والألوان"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(sehatiText("اختاري نظام الألوان ووضع العرض. يسري التغيير مباشرة ويُحفظ على هذا الجهاز."), style = MaterialTheme.typography.bodySmall)

            Text(sehatiText("الألوان"), style = MaterialTheme.typography.titleSmall)
            SehatiPalette.entries.toList().chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { palette ->
                        PaletteChoice(
                            palette = palette,
                            selected = settings.palette == palette,
                            onClick = { onPaletteSelected(palette) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }


            Text(sehatiText("تخصيص الألوان"), style = MaterialTheme.typography.titleSmall)
            Text(sehatiText("اختر اللون من لوحة الألوان أو أدخل رمز HEX يدويًا. تظهر عينة اللون بجانب الرمز."), style = MaterialTheme.typography.bodySmall)
            var draft by remember {
                mutableStateOf(settings.copy(
                    customPrimary = settings.customPrimary.ifBlank { "#075E63" },
                    customSecondary = settings.customSecondary.ifBlank { "#426B70" },
                    customBackground = settings.customBackground.ifBlank { "#F7FAF9" },
                    customSurface = settings.customSurface.ifBlank { "#FFFFFF" },
                    customText = settings.customText.ifBlank { "#191D1D" },
                    customTextSecondary = settings.customTextSecondary.ifBlank { "#414A49" }
                ))
            }
            val fields = listOf(
                "اللون الأساسي" to draft.customPrimary,
                "اللون الثانوي" to draft.customSecondary,
                "خلفية التطبيق" to draft.customBackground,
                "خلفية البطاقات" to draft.customSurface,
                "لون النص الأساسي" to draft.customText,
                "لون النص الثانوي" to draft.customTextSecondary
            )
            var activeColorField by remember { mutableStateOf<Int?>(null) }
            fields.forEachIndexed { index, field ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(runCatching { Color(android.graphics.Color.parseColor(field.second)) }.getOrDefault(Color.Gray)).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable { activeColorField = index })
                OutlinedTextField(
                    value = field.second,
                    onValueChange = { value ->
                        if (value.matches(Regex("#?[0-9A-Fa-f]{0,6}"))) {
                            val normalized = if (value.startsWith("#") || value.isEmpty()) value else "#$value"
                            draft = draft.copy(
                                customPrimary = if (index == 0) normalized else draft.customPrimary,
                                customSecondary = if (index == 1) normalized else draft.customSecondary,
                                customBackground = if (index == 2) normalized else draft.customBackground,
                                customSurface = if (index == 3) normalized else draft.customSurface,
                                customText = if (index == 4) normalized else draft.customText,
                                customTextSecondary = if (index == 5) normalized else draft.customTextSecondary
                            )
                        }
                    },
                    label = { Text(sehatiText(field.first)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                }
            }
            if (activeColorField != null) {
                Dialog(onDismissRequest = { activeColorField = null }) {
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(sehatiText("اختر لونًا"), style = MaterialTheme.typography.titleMedium)
                            Text(sehatiText("لوحة ألوان بنمط خلية النحل"), style = MaterialTheme.typography.bodySmall)
                            honeycombColors.chunked(7).forEachIndexed { rowIndex, colors ->
                                Row(Modifier.fillMaxWidth().padding(start = if (rowIndex % 2 == 0) 0.dp else 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    colors.forEach { color ->
                                        Box(Modifier.weight(1f).size(34.dp).clip(CircleShape).background(color).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape).clickable {
                                            val hex = color.toHexString()
                                            draft = when (activeColorField) {
                                                0 -> draft.copy(customPrimary = hex)
                                                1 -> draft.copy(customSecondary = hex)
                                                2 -> draft.copy(customBackground = hex)
                                                3 -> draft.copy(customSurface = hex)
                                                4 -> draft.copy(customText = hex)
                                                else -> draft.copy(customTextSecondary = hex)
                                            }
                                            activeColorField = null
                                        })
                                    }
                                }
                            }
                            Text(sehatiText("يمكنك إدخال أي رمز HEX يدويًا من الحقل بجانب العينة."), style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { activeColorField = null }, modifier = Modifier.fillMaxWidth()) { Text(sehatiText("إغلاق")) }
                        }
                    }
                }
            }
            Button(
                onClick = { onCustomColorsChanged(draft) },
                enabled = draft.hasCustomColors,
                modifier = Modifier.fillMaxWidth()
            ) { Text(sehatiText("تطبيق الألوان المخصصة")) }

            Text(sehatiText("وضع العرض"), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.mode == mode,
                        onClick = { onModeSelected(mode) },
                        label = { Text(sehatiText(mode.title)) }
                    )
                }
            }
            Text("${sehatiText("المحدد")}: ${sehatiText(settings.palette.title)} • ${sehatiText(settings.mode.title)}", style = MaterialTheme.typography.bodySmall)
            Button(onClick = onReset, modifier = Modifier.fillMaxWidth()) { Text(sehatiText("استعادة المظهر الافتراضي")) }
        }
    }
}

@Composable
private fun PaletteChoice(palette: SehatiPalette, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Card(
        modifier = modifier
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(25.dp).clip(CircleShape).background(palette.primarySeed)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(sehatiText(palette.title), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}


private val honeycombColors = listOf("#F44336", "#E91E63", "#9C27B0", "#673AB7", "#3F51B5", "#2196F3", "#03A9F4", "#00BCD4", "#009688", "#4CAF50", "#8BC34A", "#CDDC39", "#FFEB3B", "#FFC107", "#FF9800", "#FF5722", "#795548", "#9E9E9E", "#607D8B", "#B71C1C", "#880E4F", "#4A148C", "#311B92", "#1A237E", "#0D47A1", "#01579B", "#006064", "#004D40", "#1B5E20", "#33691E", "#827717", "#F57F17", "#FF6F00", "#E65100", "#BF360C", "#3E2723", "#212121", "#263238", "#EF9A9A", "#F48FB1", "#CE93D8", "#B39DDB", "#9FA8DA", "#90CAF9", "#81D4FA", "#80DEEA", "#80CBC4", "#A5D6A7", "#C5E1A5", "#E6EE9C", "#FFF59D", "#FFE082", "#FFCC80", "#FFAB91", "#BCAAA4", "#EEEEEE").map { Color(android.graphics.Color.parseColor(it)) }

private fun Color.toHexString(): String = "#%02X%02X%02X".format((red * 255).toInt().coerceIn(0, 255), (green * 255).toInt().coerceIn(0, 255), (blue * 255).toInt().coerceIn(0, 255))
