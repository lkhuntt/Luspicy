package com.luspicy.music

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Lista escolhida: null = Músicas; "fav", "album:x", "artista:x" ou "pasta:x". */
fun pertenceAoGrupo(m: MusicaLocal, grupo: String, favoritas: Set<Long>): Boolean {
    val nome = grupo.substringAfter(':')
    return when (grupo.substringBefore(':')) {
        "fav" -> m.id in favoritas
        "album" -> m.album == nome
        "artista" -> m.artista == nome
        else -> m.pastaRelativa == nome
    }
}

@Composable
fun Biblioteca(
    todas: List<MusicaLocal>,
    lista: List<MusicaLocal>,
    grupo: String?,
    onGrupo: (String?) -> Unit,
    favoritas: Set<Long>,
    onFavoritar: (Long) -> Unit,
    idAtual: Long?,
    carregando: Boolean,
    ordenacao: Ordenacao,
    onOrdenar: (Ordenacao) -> Unit,
    onTocar: (Int) -> Unit,
    onAleatorio: () -> Unit
) {
    var aba by rememberSaveable { mutableIntStateOf(0) }
    var busca by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var menuOrdem by remember { mutableStateOf(false) }
    val mostraMusicas = aba == 0 || grupo != null
    val termo = normalizarTexto(busca.orEmpty().trim())
    fun combina(vararg textos: String) = termo.isEmpty() || textos.any { normalizarTexto(it).contains(termo) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Luspicy",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { busca = if (busca == null) "" else null }) {
                Icon(if (busca == null) Icons.Filled.Search else Icons.Filled.Close, "Pesquisar")
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Mais opções") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Favoritas") },
                        onClick = {
                            onGrupo("fav")
                            menu = false
                        }
                    )
                }
            }
        }
        busca?.let { texto ->
            OutlinedTextField(
                value = texto,
                onValueChange = { busca = it },
                placeholder = { Text("Pesquisar") },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                .padding(4.dp)
        ) {
            listOf("Músicas", "Álbuns", "Artistas", "Pastas").forEachIndexed { i, nome ->
                Box(
                    Modifier.weight(1f)
                        .clip(CircleShape)
                        .background(if (aba == i) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                        .clickable {
                            aba = i
                            onGrupo(null)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        nome,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (aba == i) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (carregando && todas.isEmpty()) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        val espaco = PaddingValues(bottom = if (idAtual != null) 180.dp else 100.dp)

        if (mostraMusicas) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (grupo != null) {
                    IconButton(onClick = { onGrupo(null) }) { Icon(Icons.Filled.KeyboardArrowLeft, "Voltar") }
                }
                Text(
                    when {
                        grupo == null -> "Músicas"
                        grupo == "fav" -> "Favoritas"
                        else -> grupo.substringAfter(':').trimEnd('/').substringAfterLast('/')
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onAleatorio) { Icon(Icons.Filled.Shuffle, "Tocar em ordem aleatória") }
                Box {
                    IconButton(onClick = { menuOrdem = true }) { Icon(Icons.Filled.SwapVert, "Ordenar") }
                    DropdownMenu(expanded = menuOrdem, onDismissRequest = { menuOrdem = false }) {
                        Ordenacao.entries.forEach { opcao ->
                            DropdownMenuItem(
                                text = { Text(opcao.rotulo) },
                                onClick = {
                                    onOrdenar(opcao)
                                    menuOrdem = false
                                }
                            )
                        }
                    }
                }
            }
            val visiveis = lista.withIndex().filter { combina(it.value.titulo, it.value.artista) }
            if (visiveis.isEmpty() && !carregando) {
                Text("Nenhuma música aqui.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.weight(1f), contentPadding = espaco) {
                itemsIndexed(visiveis, key = { _, item -> item.value.id }) { _, (indice, faixa) ->
                    var opcoes by remember { mutableStateOf(false) }
                    Row(
                        Modifier.fillMaxWidth().clickable { onTocar(indice) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MiniaturaCapaFaixa(musica = faixa, selecionada = faixa.id == idAtual)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                faixa.titulo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (faixa.id == idAtual) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                faixa.artista,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            formatarTempo(faixa.duracaoMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box {
                            IconButton(onClick = { opcoes = true }) { Icon(Icons.Filled.MoreVert, "Opções da música") }
                            DropdownMenu(expanded = opcoes, onDismissRequest = { opcoes = false }) {
                                DropdownMenuItem(
                                    text = { Text(if (faixa.id in favoritas) "Remover das favoritas" else "Adicionar às favoritas") },
                                    onClick = {
                                        onFavoritar(faixa.id)
                                        opcoes = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val (tipo, icone) = when (aba) {
                1 -> "album" to Icons.Filled.Album
                2 -> "artista" to Icons.Filled.Person
                else -> "pasta" to Icons.Filled.Folder
            }
            val grupos = remember(todas, aba) {
                todas.groupBy {
                    when (aba) {
                        1 -> it.album
                        2 -> it.artista
                        else -> it.pastaRelativa
                    }
                }.toList().sortedBy { normalizarTexto(it.first) }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = espaco) {
                items(grupos.filter { combina(it.first) }) { (nome, faixas) ->
                    OutlinedCard(
                        onClick = { onGrupo("$tipo:$nome") },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(icone, contentDescription = null)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(nome.trimEnd('/').substringAfterLast('/'), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (faixas.size == 1) "1 música" else "${faixas.size} músicas",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BarraInferior(
    abaSelecionada: Int,
    onSelecionarAba: (Int) -> Unit,
    onAbrirPlayer: () -> Unit
) {
    Row(
        Modifier.navigationBarsPadding()
            .padding(horizontal = 48.dp, vertical = 10.dp)
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        val apagado = MaterialTheme.colorScheme.onSurfaceVariant
        val aceso = MaterialTheme.colorScheme.onSurface
        IconButton(onClick = { onSelecionarAba(0) }) {
            Icon(Icons.Filled.QueueMusic, "Biblioteca", tint = if (abaSelecionada == 0) aceso else apagado)
        }
        IconButton(onClick = onAbrirPlayer) { Icon(Icons.Filled.BarChart, "Tocando agora", tint = apagado) }
        IconButton(onClick = { onSelecionarAba(1) }) {
            Icon(Icons.Filled.Settings, "Configurações", tint = if (abaSelecionada == 1) aceso else apagado)
        }
    }
}
