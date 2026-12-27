package com.cysarnujon.chat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Estado visual de uma ação na página própria (v3.23.36).
 *
 * NORMAL: ação já guardada na resposta (só título e detalhe).
 * FAZENDO, FEITO, ERRO e CONFIRMACAO: mesma leitura do bloco ao
 * vivo da conversa (rodinha, visto, X e bolinha de confirmação).
 */
enum class ActionPageState { NORMAL, FAZENDO, FEITO, ERRO, CONFIRMACAO }

/** Uma ação mostrada na página própria: título e detalhe. */
data class ActionPageItem(
    val title: String,
    val detail: String,
    val state: ActionPageState = ActionPageState.NORMAL
)

/**
 * Página própria das ações (v3.23.36): pedido do usuário — o
 * "Expandir para ver tudo" da conversa fechava o aplicativo
 * porque o bloco crescia sem limite dentro da lista. Agora ele
 * abre esta tela cheia, com título, botão de voltar, rolagem
 * normal e o detalhe de cada ação ao tocar. O bloco na conversa
 * continua compacto, com rolagem dentro dele.
 */
@Composable
fun ActionsPage(
    title: String,
    subtitle: String,
    items: List<ActionPageItem>,
    onBack: () -> Unit
) {
    var openIndex by remember { mutableStateOf(-1) }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar para a conversa",
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp, end = 14.dp)
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium
                                .copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
                    .copy(alpha = 0.3f)
            )
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Nenhuma ação guardada desta resposta.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = 10.dp, vertical = 6.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(items) { index, item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    openIndex =
                                        if (openIndex == index) -1
                                        else index
                                }
                                .padding(
                                    horizontal = 6.dp, vertical = 8.dp
                                )
                        ) {
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                when (item.state) {
                                    ActionPageState.FAZENDO ->
                                        CircularProgressIndicator(
                                            modifier =
                                                Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    ActionPageState.FEITO ->
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "Feito",
                                            tint = Color(0xFF4ADE80),
                                            modifier =
                                                Modifier.size(17.dp)
                                        )
                                    ActionPageState.ERRO ->
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription =
                                                "Não consegui",
                                            tint = MaterialTheme
                                                .colorScheme.error,
                                            modifier =
                                                Modifier.size(17.dp)
                                        )
                                    ActionPageState.CONFIRMACAO ->
                                        Box(
                                            Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    MaterialTheme
                                                        .colorScheme.primary
                                                )
                                        )
                                    ActionPageState.NORMAL ->
                                        Box(
                                            Modifier
                                                .size(16.dp),
                                            contentAlignment =
                                                Alignment.Center
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        MaterialTheme
                                                            .colorScheme
                                                            .onSurfaceVariant
                                                    )
                                            )
                                        }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    item.title,
                                    style = MaterialTheme
                                        .typography.bodyLarge
                                        .copy(fontSize = 15.sp),
                                    color = MaterialTheme
                                        .colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    if (openIndex == index) {
                                        Icons.Filled.KeyboardArrowUp
                                    } else {
                                        Icons.Filled.KeyboardArrowDown
                                    },
                                    contentDescription =
                                        "Ver detalhe da ação",
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme
                                        .colorScheme.onSurfaceVariant
                                )
                            }
                            if (openIndex == index) {
                                Text(
                                    item.detail.ifBlank {
                                        "Sem detalhe guardado " +
                                            "desta ação."
                                    },
                                    style = MaterialTheme
                                        .typography.bodyMedium
                                        .copy(fontSize = 13.sp),
                                    color = MaterialTheme
                                        .colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(
                                        start = 26.dp,
                                        top = 4.dp,
                                        end = 4.dp,
                                        bottom = 2.dp
                                    )
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline
                                .copy(alpha = 0.22f)
                        )
                    }
                }
            }
        }
    }
}
