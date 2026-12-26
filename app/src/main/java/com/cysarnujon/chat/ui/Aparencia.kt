package com.cysarnujon.chat.ui

import android.content.Context
import android.graphics.drawable.Icon
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.data.Folders
import org.json.JSONObject
import kotlinx.coroutines.flow.first
import com.cysarnujon.chat.MessageAvatar

// Temas e aparência (separação em módulos, etapa 2 — v3.23.4):
// saiu do MainActivity.kt sem mudar comportamento nem visual.

@Composable
fun ThemeCard(
    def: ChatThemeDef,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable { onClick() }
            .padding(6.dp)
    ) {
        // Prévia: fundo do tema (degradê quando tem), um balão
        // de cada lado e o nome na fonte do tema.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(12.dp))
                .then(
                    if (def.gradient != null) {
                        Modifier.background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                def.gradient
                            )
                        )
                    } else {
                        Modifier.background(def.previewBg)
                    }
                )
                .border(
                    if (selected) 2.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(12.dp)
                )
                .padding(10.dp)
        ) {
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .align(Alignment.Start)
                        .clip(RoundedCornerShape(def.bubbleCornerDp.dp))
                        .background(def.colors.surface.copy(alpha = 0.92f))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        "Olá!",
                        color = def.colors.onSurface,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = def.bodyFont
                                ?: MaterialTheme.typography.bodyMedium.fontFamily
                        )
                    )
                }
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(def.bubbleCornerDp.dp))
                        .background(def.previewAccent)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        "Oi!",
                        color = def.previewFg,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = def.bodyFont
                                ?: MaterialTheme.typography.bodyMedium.fontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                def.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = def.titleFont ?: def.bodyFont
                        ?: MaterialTheme.typography.labelLarge.fontFamily,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                )
            )
            if (selected) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Filled.Check, contentDescription = "Selecionado",
                    tint = Color(0xFF4ADE80), modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}


/** Funções extras de tema (v3.13), para todos os temas. */
data class ThemeExtras(
    val animated: Boolean = false,
    val sound: Boolean = false,
    val touch: Boolean = false,
    val auto: Boolean = false,
    val dayTheme: String = "branco",
    val nightTheme: String = "preto",
    val dayHour: Int = 7,
    val nightHour: Int = 19,
    val customThemes: List<CustomThemeSpec> = emptyList()
)

fun themeExtrasToJson(extras: ThemeExtras): String {
    val obj = org.json.JSONObject()
    obj.put("animated", extras.animated)
    obj.put("sound", extras.sound)
    obj.put("touch", extras.touch)
    obj.put("auto", extras.auto)
    obj.put("dayTheme", extras.dayTheme)
    obj.put("nightTheme", extras.nightTheme)
    obj.put("dayHour", extras.dayHour)
    obj.put("nightHour", extras.nightHour)
    val arr = org.json.JSONArray()
    extras.customThemes.forEach { spec ->
        arr.put(
            org.json.JSONObject()
                .put("id", spec.id).put("label", spec.label)
                .put("bg", spec.backgroundHex)
                .put("primary", spec.primaryHex)
                .put("surface", spec.surfaceHex)
                .put("accent", spec.accentHex)
                .put("font", spec.font)
                .put("decoration", spec.decoration)
        )
    }
    obj.put("custom", arr)
    return obj.toString()
}

fun themeExtrasFromJson(json: String): ThemeExtras {
    if (json.isBlank()) return ThemeExtras()
    return try {
        val obj = org.json.JSONObject(json)
        val custom = mutableListOf<CustomThemeSpec>()
        val arr = obj.optJSONArray("custom") ?: org.json.JSONArray()
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            custom.add(
                CustomThemeSpec(
                    id = item.optString("id"),
                    label = item.optString("label", "Meu tema"),
                    backgroundHex = item.optString("bg", "#000000"),
                    primaryHex = item.optString("primary", "#FFFFFF"),
                    surfaceHex = item.optString("surface", "#17171A"),
                    accentHex = item.optString("accent", "#FFFFFF"),
                    font = item.optString("font", "padrao"),
                    decoration = item.optString("decoration", "pontos")
                )
            )
        }
        ThemeExtras(
            animated = obj.optBoolean("animated"),
            sound = obj.optBoolean("sound"),
            touch = obj.optBoolean("touch"),
            auto = obj.optBoolean("auto"),
            dayTheme = obj.optString("dayTheme", "branco"),
            nightTheme = obj.optString("nightTheme", "preto"),
            dayHour = obj.optInt("dayHour", 7).coerceIn(0, 23),
            nightHour = obj.optInt("nightHour", 19).coerceIn(0, 23),
            customThemes = custom.filter { it.id.isNotBlank() }
        )
    } catch (_: Exception) {
        ThemeExtras()
    }
}

private val THEME_COLOR_OPTIONS = listOf(
    "#000000", "#17171A", "#FFFFFF", "#F7F2E7", "#0A1220",
    "#0C1A10", "#2A1030", "#3A2410", "#F5EDE3", "#EEF7FD",
    "#22C55E", "#00B0FF", "#FF2E97", "#FF6D00", "#D4AF37",
    "#EC407A", "#8E5BD6", "#0E7C86", "#B5502A", "#E53935",
    "#1E88E5", "#66BB6A", "#F48FB1", "#7DD3FC"
)

private fun hexOf(colorInt: Int): String =
    String.format("#%06X", 0xFFFFFF and colorInt)

/** Extrai cores dominantes de uma foto, só no aparelho (v3.13). */
private fun themeSpecFromPhoto(
    context: Context, uri: Uri, label: String
): CustomThemeSpec? {
    return try {
        val input = context.contentResolver.openInputStream(uri)
            ?: return null
        val options = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = 8
        }
        val bitmap = input.use {
            android.graphics.BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        val buckets = mutableMapOf<Int, Int>()
        val stepX = (bitmap.width / 60).coerceAtLeast(1)
        val stepY = (bitmap.height / 60).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val key = android.graphics.Color.rgb(
                    android.graphics.Color.red(pixel) / 32 * 32,
                    android.graphics.Color.green(pixel) / 32 * 32,
                    android.graphics.Color.blue(pixel) / 32 * 32
                )
                buckets[key] = (buckets[key] ?: 0) + 1
                x += stepX
            }
            y += stepY
        }
        if (buckets.isEmpty()) return null
        val sorted = buckets.entries.sortedByDescending { it.value }
        val background = sorted.first().key
        fun saturation(c: Int): Int {
            val r = android.graphics.Color.red(c)
            val g = android.graphics.Color.green(c)
            val b = android.graphics.Color.blue(c)
            return maxOf(r, g, b) - minOf(r, g, b)
        }
        val colorful = sorted.map { it.key }
            .filter { saturation(it) > 60 }
        val primary = colorful.firstOrNull() ?: sorted
            .getOrNull(1)?.key ?: background
        val accent = colorful.firstOrNull { it != primary }
            ?: primary
        val bgLuminance = 0.299 * android.graphics.Color.red(background) +
            0.587 * android.graphics.Color.green(background) +
            0.114 * android.graphics.Color.blue(background)
        val surface = if (bgLuminance > 140) {
            android.graphics.Color.rgb(255, 255, 255)
        } else {
            android.graphics.Color.rgb(
                (android.graphics.Color.red(background) + 28)
                    .coerceAtMost(255),
                (android.graphics.Color.green(background) + 28)
                    .coerceAtMost(255),
                (android.graphics.Color.blue(background) + 28)
                    .coerceAtMost(255)
            )
        }
        CustomThemeSpec(
            id = "meu_" + System.currentTimeMillis(),
            label = label,
            backgroundHex = hexOf(background),
            primaryHex = hexOf(primary),
            surfaceHex = hexOf(surface),
            accentHex = hexOf(accent),
            decoration = "pontos"
        )
    } catch (_: Exception) {
        null
    }
}

@Composable
fun ThemeExtrasSection(
    extras: ThemeExtras,
    onChange: (ThemeExtras) -> Unit,
    currentThemeId: String,
    onUseTheme: (String) -> Unit
) {
    val context = LocalContext.current
    val allDefs = CHAT_THEMES +
        extras.customThemes.map { customThemeDef(it) }

    @Composable
    fun ToggleRow(
        label: String, checked: Boolean,
        onChecked: (Boolean) -> Unit
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 16.sp
                ),
                modifier = Modifier.weight(1f)
            )
            Switch(checked = checked, onCheckedChange = onChecked)
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    }

    Spacer(Modifier.height(8.dp))
    Text(
        "Funções dos temas",
        style = MaterialTheme.typography.titleMedium
    )
    Spacer(Modifier.height(4.dp))
    ToggleRow("Fundo animado", extras.animated) {
        onChange(extras.copy(animated = it))
    }
    ToggleRow("Som do tema", extras.sound) {
        onChange(extras.copy(sound = it))
    }
    ToggleRow("Efeito ao tocar", extras.touch) {
        onChange(extras.copy(touch = it))
    }
    ToggleRow("Troca automática dia/noite", extras.auto) {
        onChange(extras.copy(auto = it))
    }
    if (extras.auto) {
        @Composable
        fun ThemePickerRow(
            label: String, themeId: String,
            onPick: (String) -> Unit
        ) {
            var open by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .clickable { open = true }
                    .padding(horizontal = 6.dp, vertical = 11.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    allDefs.firstOrNull { it.id == themeId }?.label
                        ?: themeId,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = open, onDismissRequest = { open = false }
            ) {
                allDefs.forEach { def ->
                    DropdownMenuItem(
                        text = { Text(def.label) },
                        onClick = { open = false; onPick(def.id) }
                    )
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
                    .copy(alpha = 0.35f)
            )
        }

        @Composable
        fun HourRow(
            label: String, hour: Int, onHour: (Int) -> Unit
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onHour((hour + 23) % 24) }) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    String.format("%02d:00", hour),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
                IconButton(onClick = { onHour((hour + 1) % 24) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Mais")
                }
            }
        }
        ThemePickerRow("Tema do dia", extras.dayTheme) {
            onChange(extras.copy(dayTheme = it))
        }
        HourRow("Começa o dia", extras.dayHour) {
            onChange(extras.copy(dayHour = it))
        }
        ThemePickerRow("Tema da noite", extras.nightTheme) {
            onChange(extras.copy(nightTheme = it))
        }
        HourRow("Começa a noite", extras.nightHour) {
            onChange(extras.copy(nightHour = it))
        }
    }

    // Criar tema / tema de uma foto / editar e apagar os dele.
    var editing by remember { mutableStateOf<CustomThemeSpec?>(null) }
    var creating by remember { mutableStateOf(false) }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val label = "Tema da foto " +
                (extras.customThemes.count {
                    it.label.startsWith("Tema da foto")
                } + 1)
            val spec = themeSpecFromPhoto(context, uri, label)
            if (spec != null) {
                onChange(
                    extras.copy(
                        customThemes = extras.customThemes + spec
                    )
                )
                onUseTheme(spec.id)
                Toast.makeText(
                    context, "Tema criado da foto: ${spec.label}",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context, "Não consegui ler as cores dessa foto.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = { creating = true },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null,
                modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Criar meu tema")
        }
        OutlinedButton(
            onClick = { photoLauncher.launch("image/*") },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null,
                modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tema de uma foto")
        }
    }
    if (extras.customThemes.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        extras.customThemes.forEach { spec ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    spec.label,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { editing = spec }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar tema")
                }
                IconButton(onClick = {
                    onChange(
                        extras.copy(
                            customThemes = extras.customThemes
                                .filter { it.id != spec.id }
                        )
                    )
                    if (currentThemeId == spec.id) onUseTheme("preto")
                }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Apagar tema")
                }
            }
        }
    }
    val editorSpec = editing ?: if (creating) {
        remember {
            CustomThemeSpec(
                id = "meu_" + System.currentTimeMillis(),
                label = "Meu tema",
                backgroundHex = "#101018",
                primaryHex = "#7C6CF0",
                surfaceHex = "#1D1D2B",
                accentHex = "#2DD4BF"
            )
        }
    } else null
    if (editorSpec != null) {
        ThemeEditorDialog(
            initial = editorSpec,
            onDismiss = { editing = null; creating = false },
            onSave = { spec ->
                val exists = extras.customThemes.any { it.id == spec.id }
                onChange(
                    extras.copy(
                        customThemes = if (exists) {
                            extras.customThemes.map {
                                if (it.id == spec.id) spec else it
                            }
                        } else {
                            extras.customThemes + spec
                        }
                    )
                )
                editing = null
                creating = false
                onUseTheme(spec.id)
            }
        )
    }
}

@Composable
private fun ThemeEditorDialog(
    initial: CustomThemeSpec,
    onDismiss: () -> Unit,
    onSave: (CustomThemeSpec) -> Unit
) {
    var label by remember(initial.id) { mutableStateOf(initial.label) }
    var bg by remember(initial.id) { mutableStateOf(initial.backgroundHex) }
    var primary by remember(initial.id) {
        mutableStateOf(initial.primaryHex)
    }
    var surface by remember(initial.id) {
        mutableStateOf(initial.surfaceHex)
    }
    var accent by remember(initial.id) {
        mutableStateOf(initial.accentHex)
    }
    var font by remember(initial.id) { mutableStateOf(initial.font) }
    var decoration by remember(initial.id) {
        mutableStateOf(initial.decoration)
    }
    var colorTarget by remember { mutableStateOf("fundo") }

    @Composable
    fun TargetChip(id: String, text: String, hex: String) {
        val selected = colorTarget == id
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .clickable { colorTarget = id }
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Box(
                Modifier.size(16.dp).clip(CircleShape)
                    .background(
                        try {
                            Color(android.graphics.Color.parseColor(hex))
                        } catch (_: Exception) {
                            Color.Gray
                        }
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline,
                        CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Meu tema") },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nome do tema") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TargetChip("fundo", "Fundo", bg)
                    TargetChip("balao", "Balão", primary)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TargetChip("superficie", "Blocos", surface)
                    TargetChip("destaque", "Destaque", accent)
                }
                Spacer(Modifier.height(12.dp))
                THEME_COLOR_OPTIONS.chunked(6).forEach { rowColors ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowColors.forEach { hex ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(
                                        Color(
                                            android.graphics.Color
                                                .parseColor(hex)
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline,
                                        CircleShape
                                    )
                                    .clickable {
                                        when (colorTarget) {
                                            "fundo" -> bg = hex
                                            "balao" -> primary = hex
                                            "superficie" -> surface = hex
                                            else -> accent = hex
                                        }
                                    }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Fonte",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(
                        rememberScrollState()
                    )
                ) {
                    listOf(
                        "padrao" to "Padrão", "mono" to "Terminal",
                        "serifada" to "Elegante", "mao" to "De mão"
                    ).forEach { (id, text) ->
                        FilterChip(
                            selected = font == id,
                            onClick = { font = id },
                            label = { Text(text) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Desenho do fundo",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(
                        rememberScrollState()
                    )
                ) {
                    listOf(
                        "pontos" to "Pontinhos", "estrelas" to "Estrelas",
                        "bolhas" to "Bolhas", "folhas" to "Folhas",
                        "chuva" to "Chuva", "brilhos" to "Brilhos",
                        "peixes" to "Peixes", "nenhuma" to "Nenhum"
                    ).forEach { (id, text) ->
                        FilterChip(
                            selected = decoration == id,
                            onClick = { decoration = id },
                            label = { Text(text) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            label = label.ifBlank { "Meu tema" },
                            backgroundHex = bg,
                            primaryHex = primary,
                            surfaceHex = surface,
                            accentHex = accent,
                            font = font,
                            decoration = decoration
                        )
                    )
                }
            ) { Text("Salvar tema") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

// ---- Personalização (v1.9) ----

private val ACCENT_OPTIONS = listOf(
    "" to "Padrão do tema",
    "#4ADE80" to "Verde",
    "#38BDF8" to "Azul",
    "#BA68C8" to "Roxo",
    "#F48FB1" to "Rosa",
    "#FFB74D" to "Laranja",
    "#FFD54F" to "Amarelo",
    "#FF6B6B" to "Vermelho",
    "#2DD4BF" to "Turquesa"
)

@Composable
private fun ColorChoiceRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column {
        options.chunked(3).forEach { rowOptions ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
            ) {
                rowOptions.forEach { (hex, label) ->
                    val isSelected = selected.equals(hex, ignoreCase = true)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(hex) }
                            .padding(vertical = 8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hex.isBlank()) MaterialTheme.colorScheme.surfaceVariant
                                    else Color(android.graphics.Color.parseColor(hex))
                                )
                                .border(
                                    if (isSelected) 2.5.dp else 1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    CircleShape
                                )
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "Selecionado",
                                    modifier = Modifier.size(20.dp),
                                    tint = if (hex.isBlank()) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else Color.Black
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold
                                else FontWeight.Normal,
                                fontSize = 13.sp
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
                repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun AccentColorSection(accentColor: String, onChange: (String) -> Unit) {
    Text(
        "Cor dos botões, dos seletores marcados e do balão das suas mensagens.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(10.dp))
    ColorChoiceRow(ACCENT_OPTIONS, accentColor, onChange)
    Spacer(Modifier.height(12.dp))
    // Prévia
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            shape = RoundedCornerShape(22.dp, 22.dp, 7.dp, 22.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Text(
                "Assim fica a sua mensagem",
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

private val WALLPAPER_COLOR_OPTIONS = listOf(
    "" to "Sem papel de parede",
    "#101418" to "Cinza escuro",
    "#0E1A2B" to "Azul noite",
    "#12241A" to "Verde escuro",
    "#211631" to "Roxo escuro",
    "#2B1A12" to "Marrom escuro",
    "#F2EFE9" to "Creme claro",
    "#E8F0E9" to "Verde claro",
    "#E9EEF7" to "Azul claro"
)

@Composable
fun WallpaperSection(
    wallpaperColor: String,
    onColorChange: (String) -> Unit,
    wallpaperUri: String,
    onUriChange: (String) -> Unit
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            Folders.takePersistable(context, uri)
            onUriChange(uri.toString())
        }
    }
    Text(
        "Fundo atrás das mensagens da conversa: uma cor ou uma imagem sua.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(10.dp))
    ColorChoiceRow(WALLPAPER_COLOR_OPTIONS, wallpaperColor) { hex ->
        onColorChange(hex)
        if (hex.isNotBlank()) onUriChange("")
    }
    Spacer(Modifier.height(14.dp))
    Button(
        onClick = { picker.launch(arrayOf("image/*")) },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (wallpaperUri.isBlank()) "Escolher imagem" else "Trocar imagem")
    }
    if (wallpaperUri.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { onUriChange("") },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) { Text("Remover imagem") }
    }
}

@Composable
private fun ChoiceListSection(
    description: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Text(
        description,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(10.dp))
    options.forEach { (id, label) ->
        val isSelected = selected == id
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelect(id) }
                .padding(horizontal = 6.dp, vertical = 13.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                ),
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Selecionado",
                    tint = Color(0xFF4ADE80)
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
}

@Composable
fun BubbleStyleSection(bubbleStyle: String, onChange: (String) -> Unit) {
    ChoiceListSection(
        description = "Formato do bloco das mensagens.",
        options = listOf(
            "arredondado" to "Arredondado (padrão)",
            "quadrado" to "Quadrado",
            "sem" to "Sem balão (só o texto)"
        ),
        selected = bubbleStyle,
        onSelect = onChange
    )
    Spacer(Modifier.height(16.dp))
    // Prévia dos dois lados
    Row(Modifier.fillMaxWidth()) {
        Surface(
            shape = when (bubbleStyle) {
                "quadrado" -> RoundedCornerShape(6.dp)
                "sem" -> RoundedCornerShape(0.dp)
                else -> RoundedCornerShape(22.dp, 22.dp, 22.dp, 7.dp)
            },
            color = if (bubbleStyle == "sem") Color.Transparent
            else MaterialTheme.colorScheme.surface,
            contentColor = if (bubbleStyle == "sem") {
                MaterialTheme.colorScheme.onBackground
            } else MaterialTheme.colorScheme.onSurface
        ) {
            Text(
                "Resposta da IA",
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            shape = when (bubbleStyle) {
                "quadrado" -> RoundedCornerShape(6.dp)
                "sem" -> RoundedCornerShape(0.dp)
                else -> RoundedCornerShape(22.dp, 22.dp, 7.dp, 22.dp)
            },
            color = if (bubbleStyle == "sem") Color.Transparent
            else MaterialTheme.colorScheme.primary,
            contentColor = if (bubbleStyle == "sem") {
                MaterialTheme.colorScheme.onBackground
            } else MaterialTheme.colorScheme.onPrimary
        ) {
            Text(
                "Sua mensagem",
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
fun AvatarsSection(
    showAvatars: Boolean,
    onShowAvatarsChange: (Boolean) -> Unit,
    userAvatarUri: String,
    onUserAvatarUriChange: (String) -> Unit,
    aiAvatarUri: String,
    onAiAvatarUriChange: (String) -> Unit
) {
    val context = LocalContext.current
    var pickingForUser by remember { mutableStateOf(true) }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            Folders.takePersistable(context, uri)
            if (pickingForUser) onUserAvatarUriChange(uri.toString())
            else onAiAvatarUriChange(uri.toString())
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Mostrar avatares nas mensagens",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                "Uma fotinha redonda ao lado de cada mensagem, sua e da IA.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = showAvatars, onCheckedChange = onShowAvatarsChange)
    }
    Spacer(Modifier.height(16.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        MessageAvatar(userAvatarUri, isUser = true)
        Spacer(Modifier.width(12.dp))
        Text("Seu avatar", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = {
            pickingForUser = true
            picker.launch(arrayOf("image/*"))
        }) { Text(if (userAvatarUri.isBlank()) "Escolher foto" else "Trocar") }
        if (userAvatarUri.isNotBlank()) {
            IconButton(onClick = { onUserAvatarUriChange("") }) {
                Icon(Icons.Filled.Delete, contentDescription = "Remover seu avatar")
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        MessageAvatar(aiAvatarUri, isUser = false)
        Spacer(Modifier.width(12.dp))
        Text("Avatar da IA", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = {
            pickingForUser = false
            picker.launch(arrayOf("image/*"))
        }) { Text(if (aiAvatarUri.isBlank()) "Escolher foto" else "Trocar") }
        if (aiAvatarUri.isNotBlank()) {
            IconButton(onClick = { onAiAvatarUriChange("") }) {
                Icon(Icons.Filled.Delete, contentDescription = "Remover avatar da IA")
            }
        }
    }
}

@Composable
fun SpacingSection(messageSpacing: String, onChange: (String) -> Unit) {
    ChoiceListSection(
        description = "Distância entre uma mensagem e outra na conversa.",
        options = listOf(
            "juntinhas" to "Juntinhas",
            "normal" to "Normal",
            "separadas" to "Separadas"
        ),
        selected = messageSpacing,
        onSelect = onChange
    )
}
