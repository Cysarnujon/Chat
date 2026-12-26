package com.cysarnujon.chat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.control.TvControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Separação em módulos, etapa 7 (v3.23.12): a seção da
// TV, dentro de Dispositivos, saiu do arquivo principal
// para cá. Só movimento de código.

@Composable
fun TvSection(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf(TvControl.host(context)) }
    var code by remember { mutableStateOf("") }
    var paired by remember {
        mutableStateOf(TvControl.isPaired(context))
    }
    var found by remember {
        mutableStateOf<List<TvControl.FoundTv>>(emptyList())
    }
    var statusText by remember {
        mutableStateOf(
            if (paired) {
                "Pareada pela rota " +
                    TvControl.routeLabel(context) + ". " +
                    "Conectada" + TvControl.tvName(context)
                    .takeIf { it.isNotBlank() }
                    ?.let { " em $it" }.orEmpty() +
                    " ($host)."
            } else if (host.isNotBlank()) {
                "Endereço salvo ($host), falta parear."
            } else {
                "Não conectada ainda."
            }
        )
    }
    var busy by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf(false) }

    // Controle remoto visual igual ao do repositório
    // teclado, em tela cheia e compacto (v3.17):
    // só o controle na tela, cabendo inteiro sem
    // rolar. Mesmas ferramentas tv_*; nada removido.
    val remoteEnabled = paired && !busy
    fun tvSend(
        name: String,
        args: org.json.JSONObject =
            org.json.JSONObject()
    ) {
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                TvControl.execute(context, name, args)
            }
            busy = false
            statusText = result.optString("mensagem")
                .ifBlank {
                    result.optString("erro").ifBlank {
                        "A TV não respondeu."
                    }
                }
        }
    }
    fun tvKey(tecla: String) = tvSend(
        "tv_tecla",
        org.json.JSONObject().put("tecla", tecla)
    )
    // Cores do controle do teclado.
    val tvInk = Color.White
    val tvMuted = Color(0xFFA7AEBA)
    val tvBtnBg = Color(0xFF26282E)
    val tvPanelBg = Color(0xFF1B1C20)
    val tvAccent = Color(0xFF7FD4FF)
    var showOptions by remember { mutableStateOf(!paired) }
    var showExtra by remember { mutableStateOf(false) }

    @Composable
    fun TvBtn(
        label: String,
        modifier: Modifier = Modifier,
        heightDp: Int = 46,
        bg: Color = tvBtnBg,
        fg: Color = tvInk,
        radiusDp: Int = 14,
        fontSp: Int = 15,
        onClick: () -> Unit
    ) {
        Button(
            onClick = onClick,
            enabled = remoteEnabled,
            modifier = modifier.height(heightDp.dp),
            shape = RoundedCornerShape(radiusDp.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = bg,
                contentColor = fg,
                disabledContainerColor = bg.copy(alpha = 0.45f),
                disabledContentColor = fg.copy(alpha = 0.45f)
            ),
            contentPadding = androidx.compose.foundation.layout
                .PaddingValues(horizontal = 4.dp, vertical = 0.dp)
        ) {
            Text(label, maxLines = 1, fontSize = fontSp.sp)
        }
    }
    @Composable
    fun TvIconBtn(
        icon: ImageVector,
        description: String,
        modifier: Modifier = Modifier,
        heightDp: Int = 46,
        bg: Color = tvBtnBg,
        fg: Color = tvInk,
        radiusDp: Int = 14,
        onClick: () -> Unit
    ) {
        Button(
            onClick = onClick,
            enabled = remoteEnabled,
            modifier = modifier.height(heightDp.dp),
            shape = RoundedCornerShape(radiusDp.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = bg,
                contentColor = fg,
                disabledContainerColor = bg.copy(alpha = 0.45f),
                disabledContentColor = fg.copy(alpha = 0.45f)
            ),
            contentPadding = androidx.compose.foundation.layout
                .PaddingValues(horizontal = 4.dp, vertical = 0.dp)
        ) {
            Icon(icon, contentDescription = description,
                modifier = Modifier.size(24.dp))
        }
    }
    @Composable
    fun TvRow(content: @Composable RowScope.() -> Unit) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) { content() }
        Spacer(Modifier.height(6.dp))
    }

    Box(Modifier.fillMaxSize()) {
    BoxWithConstraints(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Escala proporcional à altura (e largura)
        // disponível: o desenho tem ~830dp de altura
        // (~934dp com o painel extra aberto) e 340dp
        // de largura; encolhe pra caber inteiro.
        val designHeight = if (showExtra) 934f else 830f
        val scale = minOf(
            1f,
            maxHeight.value / designHeight,
            maxWidth.value / 352f
        ).coerceAtLeast(0.5f)
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                baseDensity.density * scale,
                baseDensity.fontScale
            )
        ) {
    Column(
        Modifier.width(340.dp)
            .background(tvPanelBg, RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        // Topo: menu | PHILIPS / AMBILIGHT | power vermelho.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvIconBtn(
                Icons.Filled.Menu, "Opções do controle",
                Modifier.size(52.dp), heightDp = 52,
                bg = Color.Transparent
            ) { showOptions = !showOptions }
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("PHILIPS", color = tvInk, fontSize = 20.sp,
                    fontWeight = FontWeight.Bold)
                Text("AMBILIGHT", color = tvAccent, fontSize = 13.sp,
                    fontWeight = FontWeight.Bold)
            }
            TvIconBtn(
                Icons.Filled.PowerSettingsNew, "Ligar/Desligar",
                Modifier.size(52.dp), heightDp = 52,
                fg = Color(0xFFFF5252), radiusDp = 26
            ) {
                tvSend(
                    "tv_ligar_desligar",
                    org.json.JSONObject().put("acao", "alternar")
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // Fonte, play/pause, pesquisar, configurações da TV.
        TvRow {
            TvIconBtn(Icons.Filled.Input, "Fonte",
                Modifier.weight(1f)) {
                tvSend(
                    "tv_entrada",
                    org.json.JSONObject().put("entrada", "entradas")
                )
            }
            TvIconBtn(Icons.Filled.PlayArrow, "Play/Pause",
                Modifier.weight(1f)) { tvKey("play_pause") }
            TvIconBtn(Icons.Filled.Search, "Pesquisar",
                Modifier.weight(1f), fg = tvAccent) {
                tvKey("pesquisar")
            }
            TvIconBtn(Icons.Filled.Settings, "Configurações da TV",
                Modifier.weight(1f)) { tvKey("configuracoes") }
        }
        // Barrinhas coloridas, como no teclado. O Chat ainda
        // não tem essas teclas: tocar só avisa, sem mandar nada.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Color(0xFFE53935), Color(0xFF43A047),
                Color(0xFFFDD835), Color(0xFF1E88E5)
            ).forEach { barColor ->
                Box(
                    Modifier.weight(1f).height(24.dp)
                        .background(barColor, RoundedCornerShape(8.dp))
                        .clickable(enabled = remoteEnabled) {
                            statusText = "Os botões coloridos ainda " +
                                "não funcionam no Chat."
                        }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // Atalhos brancos grandes, 2 por fileira.
        TvRow {
            TvBtn("NETFLIX", Modifier.weight(1f), heightDp = 56,
                bg = Color.White, fg = Color(0xFFE50914),
                radiusDp = 12, fontSp = 17) {
                tvSend("tv_abrir_aplicativo",
                    org.json.JSONObject().put("aplicativo", "Netflix"))
            }
            TvBtn("YouTube", Modifier.weight(1f), heightDp = 56,
                bg = Color.White, fg = Color(0xFF202124),
                radiusDp = 12, fontSp = 17) {
                tvSend("tv_abrir_aplicativo",
                    org.json.JSONObject().put("aplicativo", "YouTube"))
            }
        }
        TvRow {
            TvBtn("prime video", Modifier.weight(1f), heightDp = 56,
                bg = Color.White, fg = Color(0xFF00A8E1),
                radiusDp = 12, fontSp = 17) {
                tvSend("tv_abrir_aplicativo",
                    org.json.JSONObject()
                        .put("aplicativo", "Prime Video"))
            }
            TvIconBtn(Icons.Filled.Apps, "Menu de aplicativos",
                Modifier.weight(1f), heightDp = 56,
                bg = Color.White, fg = Color(0xFF202124),
                radiusDp = 12) { tvKey("menu") }
        }
        // Balancins verticais: volume e canal, 123 no centro.
        @Composable
        fun Rocker(
            modifier: Modifier = Modifier,
            upLabel: String, midIcon: ImageVector,
            midDescription: String, downLabel: String,
            onUp: () -> Unit, onMid: () -> Unit,
            onDown: () -> Unit
        ) {
            Column(
                modifier.height(132.dp)
                    .background(tvBtnBg, RoundedCornerShape(18.dp))
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TvBtn(upLabel, Modifier.fillMaxWidth().weight(1f),
                    heightDp = 40, bg = Color.Transparent,
                    fontSp = 22, onClick = onUp)
                TvIconBtn(midIcon, midDescription,
                    Modifier.fillMaxWidth().weight(1f),
                    heightDp = 40, bg = Color.Transparent,
                    fg = tvMuted, onClick = onMid)
                TvBtn(downLabel, Modifier.fillMaxWidth().weight(1f),
                    heightDp = 40, bg = Color.Transparent,
                    fontSp = 22, onClick = onDown)
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Rocker(
                Modifier.weight(1f),
                "+", Icons.Filled.VolumeOff, "Mudo", "−",
                onUp = {
                    tvSend("tv_volume",
                        org.json.JSONObject().put("acao", "subir"))
                },
                onMid = {
                    tvSend("tv_volume",
                        org.json.JSONObject().put("acao", "mudo"))
                },
                onDown = {
                    tvSend("tv_volume",
                        org.json.JSONObject().put("acao", "descer"))
                }
            )
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TvBtn("123", Modifier.size(76.dp), heightDp = 76,
                    radiusDp = 38, fontSp = 17) {
                    showExtra = !showExtra
                }
                Spacer(Modifier.height(4.dp))
                TvIconBtn(Icons.Filled.Pause, "Play/Pause",
                    Modifier.size(width = 64.dp, height = 48.dp),
                    heightDp = 48, bg = Color.Transparent) {
                    tvKey("play_pause")
                }
            }
            Rocker(
                Modifier.weight(1f),
                "+", Icons.Filled.FormatListBulleted,
                "Informações / lista", "−",
                onUp = { tvKey("canal_mais") },
                onMid = { tvKey("info") },
                onDown = { tvKey("canal_menos") }
            )
        }
        Spacer(Modifier.height(6.dp))
        if (showExtra) {
            // O que já existia no Chat e não cabe no desenho do
            // teclado: Globoplay e entradas HDMI.
            TvRow {
                TvBtn("Globoplay", Modifier.weight(1f),
                    heightDp = 46, bg = Color.White,
                    fg = Color(0xFF202124), radiusDp = 12) {
                    tvSend("tv_abrir_aplicativo",
                        org.json.JSONObject()
                            .put("aplicativo", "Globoplay"))
                }
            }
            TvRow {
                listOf("hdmi1", "hdmi2", "hdmi3", "hdmi4")
                    .forEach { entrada ->
                        TvBtn(entrada.uppercase(),
                            Modifier.weight(1f)) {
                            tvSend("tv_entrada",
                                org.json.JSONObject()
                                    .put("entrada", entrada))
                        }
                    }
            }
        }
        // Voltar / TV-EXIT / Home.
        TvRow {
            TvIconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Voltar",
                Modifier.weight(1f)) { tvKey("voltar") }
            TvBtn("TV / EXIT", Modifier.weight(1f),
                fontSp = 14) { tvKey("voltar") }
            TvIconBtn(Icons.Filled.Home, "Home",
                Modifier.weight(1f)) { tvKey("home") }
        }
        // Direcional em losango com OK circular no centro,
        // cantos TV GUIDE / MENU / OPTIONS / CC.
        Box(
            Modifier.fillMaxWidth().height(252.dp)
                .background(tvPanelBg, RoundedCornerShape(20.dp))
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = minOf(size.width, size.height) * 0.44f
                val diamond = androidx.compose.ui.graphics.Path()
                    .apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                drawPath(diamond, Color(0xFF26282E))
                drawPath(
                    diamond, Color(0xFF3A3D44),
                    style = androidx.compose.ui.graphics.drawscope
                        .Stroke(width = 1.dp.toPx())
                )
            }
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = remoteEnabled) {
                            tvKey("guia")
                        }) {
                        Text("TV GUIDE", color = tvMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvIconBtn(Icons.Filled.KeyboardArrowUp,
                            "Cima", Modifier.size(56.dp),
                            heightDp = 56, bg = Color.Transparent) {
                            tvKey("cima")
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = remoteEnabled) {
                            tvKey("menu")
                        }) {
                        Text("MENU", color = tvMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(
                                Alignment.TopEnd).padding(10.dp))
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvIconBtn(Icons.Filled.KeyboardArrowLeft,
                            "Esquerda", Modifier.size(56.dp),
                            heightDp = 56, bg = Color.Transparent) {
                            tvKey("esquerda")
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvBtn("OK", Modifier.size(64.dp),
                            heightDp = 64, bg = Color(0xFF33363E),
                            radiusDp = 32, fontSp = 17) {
                            tvKey("ok")
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvIconBtn(Icons.Filled.KeyboardArrowRight,
                            "Direita", Modifier.size(56.dp),
                            heightDp = 56, bg = Color.Transparent) {
                            tvKey("direita")
                        }
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = remoteEnabled) {
                            tvKey("menu")
                        }) {
                        Text("OPTIONS", color = tvMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(
                                Alignment.BottomStart).padding(10.dp))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvIconBtn(Icons.Filled.KeyboardArrowDown,
                            "Baixo", Modifier.size(56.dp),
                            heightDp = 56, bg = Color.Transparent) {
                            tvKey("baixo")
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = remoteEnabled) {
                            tvKey("info")
                        }) {
                        Text("CC", color = tvMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(
                                Alignment.BottomEnd).padding(10.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // Mídia: anterior, pause, teclado (abre o painel extra),
        // play, próxima.
        TvRow {
            TvIconBtn(Icons.Filled.SkipPrevious, "Anterior",
                Modifier.weight(1f)) { tvKey("anterior") }
            TvIconBtn(Icons.Filled.Pause, "Pause",
                Modifier.weight(1f)) { tvKey("pause") }
            TvIconBtn(Icons.Filled.Keyboard,
                "Entradas HDMI e Globoplay",
                Modifier.weight(1f),
                fg = if (showExtra) tvAccent else tvInk) {
                showExtra = !showExtra
            }
            TvIconBtn(Icons.Filled.PlayArrow, "Play",
                Modifier.weight(1f)) { tvKey("play") }
            TvIconBtn(Icons.Filled.SkipNext, "Próxima",
                Modifier.weight(1f)) { tvKey("proximo") }
        }
        // Rodapé igual ao teclado.
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PHILIPS", color = tvInk, fontSize = 15.sp,
                fontWeight = FontWeight.Bold)
            Text(
                "●  " + if (paired) {
                    "Pareada" + TvControl.tvName(context)
                        .takeIf { it.isNotBlank() }
                        ?.let { " · $it" }.orEmpty() +
                        if (host.isNotBlank()) " · $host" else ""
                } else {
                    "Não pareada"
                } + "  ●",
                color = tvAccent, fontSize = 11.sp
            )
            Text(
                statusText,
                color = tvMuted, fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
        }
    }
    if (showOptions || !paired) {
    // Opções por cima da parte de baixo do controle,
    // roláveis; o controle continua inteiro atrás.
    Surface(
        modifier = Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth().fillMaxHeight(0.58f),
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(
            topStart = 18.dp, topEnd = 18.dp
        )
    ) {
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("Voltar")
        }
        Spacer(Modifier.weight(1f))
        if (paired) {
            TextButton(onClick = { showOptions = false }) {
                Text("Fechar opções")
            }
        }
    }
    Text(
        statusText,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.SemiBold
        )
    )
    if (!paired) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Pareie a TV abaixo para usar o controle.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = {
            busy = true
            statusText = "Procurando a TV na rede..."
            scope.launch {
                val list = withContext(Dispatchers.IO) {
                    TvControl.discover(context)
                }
                busy = false
                found = list
                statusText = if (list.isEmpty()) {
                    "Não achei a TV. Ela precisa estar " +
                        "ligada e no mesmo Wi-Fi do celular."
                } else {
                    "Achei ${list.size} TV(s). Toque numa " +
                        "para parear."
                }
            }
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text("Procurar TV na rede")
    }
    found.forEach { tv ->
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                host = tv.host
                TvControl.saveAddress(context, tv.host, tv.name)
                statusText = "TV escolhida: ${tv.name} " +
                    "(${tv.host}). Toque em Parear."
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("${tv.name} · ${tv.host}")
        }
    }
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = host,
        onValueChange = { host = it.trim() },
        label = {
            Text("Endereço da TV (ex.: 192.168.0.20)")
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp)
    )
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = {
            busy = true
            statusText = "Pedindo pareamento... a TV vai " +
                "mostrar um código."
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    TvControl.startPairing(context, host)
                }
                busy = false
                pairing = result.optBoolean("ok", false)
                statusText = result.optString("mensagem")
                    .ifBlank {
                        result.optString("erro").ifBlank {
                            "Não consegui parear."
                        }
                    }
            }
        },
        enabled = !busy && host.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text(if (paired) "Parear de novo" else "Parear")
    }
    if (pairing) {
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = code,
            onValueChange = {
                code = it.filter { c -> c.isLetterOrDigit() }
                    .uppercase().take(6)
            },
            label = { Text("Código/PIN que a TV mostra") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp)
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        TvControl.finishPairing(context, code)
                    }
                    busy = false
                    paired = TvControl.isPaired(context)
                    if (paired) {
                        pairing = false
                        code = ""
                    }
                    statusText = result.optString("mensagem")
                        .ifBlank {
                            result.optString("erro").ifBlank {
                                "Código não aceito."
                            }
                        }
                }
            },
            enabled = !busy && code.length in 3..6,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("Confirmar código/PIN")
        }
    }
    Spacer(Modifier.height(10.dp))
    OutlinedButton(
        onClick = {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    if (host.isNotBlank()) {
                        TvControl.saveAddress(context, host)
                    }
                    TvControl.execute(
                        context, "tv_status",
                        org.json.JSONObject()
                    )
                }
                busy = false
                statusText = result.optString("mensagem")
                    .ifBlank {
                        result.optString("erro").ifBlank {
                            "A TV não respondeu."
                        }
                    }
            }
        },
        enabled = !busy && host.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text("Testar conexão")
    }
    if (paired || host.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                TvControl.disconnect(context)
                paired = false
                pairing = false
                statusText = "Desconectada neste aparelho."
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("Desconectar")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                TvControl.revoke(context)
                paired = false
                pairing = false
                host = ""
                found = emptyList()
                statusText = "Pareamento revogado neste " +
                    "aparelho. Para usar de novo, pareie " +
                    "outra vez."
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("Revogar pareamento")
        }
    }
    Spacer(Modifier.height(8.dp))
    val clipboard = LocalClipboardManager.current
    OutlinedButton(
        onClick = {
            clipboard.setText(
                androidx.compose.ui.text.AnnotatedString(
                    TvControl.diagnostic(context)
                )
            )
            statusText = "Diagnóstico copiado. Cole na " +
                "conversa com o Trevor."
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text("Copiar diagnóstico")
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "Como conectar, uma vez só:\n" +
            "1. Ligue a TV Philips (sistema do Google) e " +
            "deixe no mesmo Wi-Fi do celular.\n" +
            "2. Toque em Procurar TV na rede e escolha a " +
            "sua TV (ou digite o endereço dela).\n" +
            "3. Toque em Parear: o aplicativo tenta o " +
            "Google TV e, se a TV não responder, a " +
            "Philips sozinho. A TV mostra um código " +
            "ou PIN; digite aqui rapidinho e " +
            "confirme.\n" +
            "Pronto: ela pode ligar/desligar, mexer no " +
            "volume, usar as setinhas/OK, abrir " +
            "aplicativos como YouTube e trocar a " +
            "entrada, quando você pedir na conversa ou " +
            "na chamada. Só rede local. Se a TV estiver " +
            "em descanso profundo e a rede dela " +
            "desligar, ela pode não acordar pelo " +
            "aplicativo.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    }
    }
    }
    }

}
