package gr.bibles.oldtestament.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.bibles.oldtestament.data.ReaderSettings
import gr.bibles.oldtestament.data.ReadingFont
import gr.bibles.oldtestament.data.ReadingMode
import gr.bibles.oldtestament.data.ReadingTheme
import gr.bibles.oldtestament.ui.components.rememberHaptics
import gr.bibles.oldtestament.ui.theme.InterFontFamily
import gr.bibles.oldtestament.ui.theme.LiterataFontFamily
import gr.bibles.oldtestament.ui.theme.LocalReadingPalette
import gr.bibles.oldtestament.ui.theme.OldTestamentTheme
import gr.bibles.oldtestament.ui.theme.toFontFamily
import gr.bibles.oldtestament.ui.theme.toPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextOptionsSheet(
    settings: ReaderSettings,
    onDismiss: () -> Unit,
    onThemeChange: (ReadingTheme) -> Unit,
    onFontChange: (ReadingFont) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onJustifyChange: (Boolean) -> Unit,
    onShowVerseNumbersChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onParallelVisibilityChange: (Boolean, Boolean, Boolean) -> Unit
) {
    val palette = LocalReadingPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surfaceElevated,
        contentColor = palette.ink,
        scrimColor = Color.Black.copy(alpha = 0.25f),
        modifier = Modifier
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(top = 8.dp)
    ) {
        TextOptionsContent(
            settings = settings,
            onThemeChange = onThemeChange,
            onFontChange = onFontChange,
            onFontSizeChange = onFontSizeChange,
            onLineHeightChange = onLineHeightChange,
            onJustifyChange = onJustifyChange,
            onShowVerseNumbersChange = onShowVerseNumbersChange,
            onKeepScreenOnChange = onKeepScreenOnChange,
            onParallelVisibilityChange = onParallelVisibilityChange
        )
    }
}

@Composable
fun TextOptionsContent(
    settings: ReaderSettings,
    onThemeChange: (ReadingTheme) -> Unit,
    onFontChange: (ReadingFont) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onJustifyChange: (Boolean) -> Unit,
    onShowVerseNumbersChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onParallelVisibilityChange: (Boolean, Boolean, Boolean) -> Unit
) {
    val palette = LocalReadingPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
            .navigationBarsPadding()
            .padding(top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Εμφάνιση κειμένου",
            fontFamily = LiterataFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 19.sp,
            color = palette.ink
        )

        TextOptionsControls(
            settings = settings,
            showParallelControls = settings.readingMode == ReadingMode.PARALLEL,
            onThemeChange = onThemeChange,
            onFontChange = onFontChange,
            onFontSizeChange = onFontSizeChange,
            onLineHeightChange = onLineHeightChange,
            onJustifyChange = onJustifyChange,
            onShowVerseNumbersChange = onShowVerseNumbersChange,
            onKeepScreenOnChange = onKeepScreenOnChange,
            onParallelVisibilityChange = onParallelVisibilityChange
        )
    }
}

@Composable
fun TextOptionsControls(
    settings: ReaderSettings,
    showParallelControls: Boolean,
    onThemeChange: (ReadingTheme) -> Unit,
    onFontChange: (ReadingFont) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onJustifyChange: (Boolean) -> Unit,
    onShowVerseNumbersChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onParallelVisibilityChange: (Boolean, Boolean, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReadingPalette.current
    val haptics = rememberHaptics()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Theme Swatches
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Θέμα")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReadingTheme.entries.forEach { theme ->
                    val tp = theme.toPalette()
                    val selected = settings.theme == theme
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (!selected) haptics.tick()
                                onThemeChange(theme)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tp.background)
                                .border(
                                    width = if (selected) 2.dp else 0.75.dp,
                                    color = if (selected) palette.accent else tp.divider,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = theme.label,
                                    tint = tp.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = theme.label,
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.accent else palette.secondaryInk
                        )
                    }
                }
            }
        }

        // Font Family
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Γραμματοσειρά")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                border = BorderStroke(0.5.dp, palette.divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    ReadingFont.entries.forEach { font ->
                        val selected = settings.fontFamily == font
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 42.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    if (!selected) haptics.tick()
                                    onFontChange(font)
                                },
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) palette.surfaceElevated else Color.Transparent,
                            shadowElevation = if (selected) 1.dp else 0.dp
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp)) {
                                Text(
                                    text = font.label,
                                    fontFamily = font.toFontFamily(),
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) palette.ink else palette.secondaryInk,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Font Size
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("Μέγεθος")
                Text(
                    text = "${settings.fontSizeSp.roundToInt()} pt",
                    fontFamily = InterFontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accent
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            haptics.tick()
                            onFontSizeChange((settings.fontSizeSp - 1f).coerceAtLeast(14f))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Α",
                        fontFamily = LiterataFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.secondaryInk
                    )
                }
                Slider(
                    value = settings.fontSizeSp,
                    onValueChange = { onFontSizeChange(it.roundToInt().toFloat()) },
                    valueRange = 14f..28f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.divider
                    )
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            haptics.tick()
                            onFontSizeChange((settings.fontSizeSp + 1f).coerceAtMost(28f))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Α",
                        fontFamily = LiterataFontFamily,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.ink
                    )
                }
            }
        }

        // Line Spacing
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("Διάστιχο")
            val presets = listOf(1.45f to "Στενό", 1.65f to "Άνετο", 1.85f to "Αραιό")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.surface,
                border = BorderStroke(0.5.dp, palette.divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    presets.forEach { (value, label) ->
                        val selected = kotlin.math.abs(settings.lineHeightMultiplier - value) < 0.05f
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .clickable {
                                    if (!selected) haptics.tick()
                                    onLineHeightChange(value)
                                },
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) palette.surfaceElevated else Color.Transparent,
                            shadowElevation = if (selected) 1.dp else 0.dp
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(
                                    text = label,
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) palette.ink else palette.secondaryInk
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = palette.divider)

        OptionToggleRow(
            title = "Πλήρης στοίχιση (Justify)",
            checked = settings.textAlignJustify,
            onCheckedChange = {
                haptics.tick()
                onJustifyChange(it)
            }
        )
        OptionToggleRow(
            title = "Εμφάνιση αριθμών στίχων",
            checked = settings.showVerseNumbers,
            onCheckedChange = {
                haptics.tick()
                onShowVerseNumbersChange(it)
            }
        )
        OptionToggleRow(
            title = "Διατήρηση οθόνης ανοιχτής",
            checked = settings.keepScreenOn,
            onCheckedChange = {
                haptics.tick()
                onKeepScreenOnChange(it)
            }
        )

        if (showParallelControls) {
            HorizontalDivider(thickness = 0.5.dp, color = palette.divider)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel("Κείμενα στην παράλληλη προβολή")
                ParallelCheckRow(
                    label = "Πρωτότυπο (Ο΄)",
                    checked = settings.parallelShowOriginal,
                    onCheckedChange = { checked ->
                        if (checked || settings.parallelShowKolitsaras || settings.parallelShowTrempelas) {
                            haptics.tick()
                            onParallelVisibilityChange(checked, settings.parallelShowKolitsaras, settings.parallelShowTrempelas)
                        }
                    }
                )
                ParallelCheckRow(
                    label = "Ερμηνεία Κολιτσάρα",
                    checked = settings.parallelShowKolitsaras,
                    onCheckedChange = { checked ->
                        if (checked || settings.parallelShowOriginal || settings.parallelShowTrempelas) {
                            haptics.tick()
                            onParallelVisibilityChange(settings.parallelShowOriginal, checked, settings.parallelShowTrempelas)
                        }
                    }
                )
                ParallelCheckRow(
                    label = "Ερμηνεία Τρεμπέλα",
                    checked = settings.parallelShowTrempelas,
                    onCheckedChange = { checked ->
                        if (checked || settings.parallelShowOriginal || settings.parallelShowKolitsaras) {
                            haptics.tick()
                            onParallelVisibilityChange(settings.parallelShowOriginal, settings.parallelShowKolitsaras, checked)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalReadingPalette.current
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.secondaryInk
    )
}

@Composable
private fun OptionToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalReadingPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontFamily = InterFontFamily,
            fontSize = 14.5.sp,
            color = palette.ink
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.secondaryInk,
                uncheckedTrackColor = palette.surface,
                uncheckedBorderColor = palette.divider
            )
        )
    }
}

@Composable
private fun ParallelCheckRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalReadingPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = palette.accent,
                checkmarkColor = palette.onAccent,
                uncheckedColor = palette.secondaryInk
            )
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 14.sp,
            color = palette.ink
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TextOptionsPreview() {
    OldTestamentTheme(readingTheme = ReadingTheme.PAPER) {
        Surface(color = LocalReadingPalette.current.surfaceElevated) {
            TextOptionsContent(
                settings = ReaderSettings(readingMode = ReadingMode.PARALLEL),
                onThemeChange = {},
                onFontChange = {},
                onFontSizeChange = {},
                onLineHeightChange = {},
                onJustifyChange = {},
                onShowVerseNumbersChange = {},
                onKeepScreenOnChange = {},
                onParallelVisibilityChange = { _, _, _ -> }
            )
        }
    }
}
