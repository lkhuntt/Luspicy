package com.luspicy.music

import android.app.Activity
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlin.random.Random

@Composable
fun TelaCheiaPlayer(
    musica: MusicaLocal,
    favorita: Boolean,
    onFavoritar: () -> Unit,
    timerRestanteMs: Long,
    onDefinirTimer: (Int) -> Unit,
    capa: Bitmap?,
    corDestaque: Color?,
    temaAtual: TemaApp,
    estaTocando: Boolean,
    repetirFaixa: Boolean,
    ordemAleatoria: Boolean,
    velocidade: Float,
    progresso: Float,
    posicaoAtualMs: Int,
    duracaoTotalMs: Int,
    podeAnterior: Boolean,
    podeProxima: Boolean,
    onFechar: () -> Unit,
    onPlayPause: () -> Unit,
    onRepetir: () -> Unit,
    onAlternarAleatorio: () -> Unit,
    onVoltar10s: () -> Unit,
    onAvancar10s: () -> Unit,
    onAnterior: () -> Unit,
    onProxima: () -> Unit,
    onSelecionarVelocidade: (Int) -> Unit,
    onArrastarProgresso: (Float) -> Unit,
    onSoltarProgresso: () -> Unit
) {
    var menuTimer by remember { mutableStateOf(false) }
    val fundo = lerp(Color.Black, corDestaque ?: Color(0xFF3A3A55), 0.18f)
    // O player é sempre escuro; nos temas claros, o destaque vira branco.
    val destaque = if (temaAtual.ehEscuro) MaterialTheme.colorScheme.primary else Color.White
    val secundaria = Color(0xFFB8BEC7)

    // Ícones claros na barra de status enquanto o player está aberto.
    val view = LocalView.current
    DisposableEffect(Unit) {
        val janela = (view.context as Activity).window
        val barras = WindowCompat.getInsetsController(janela, view)
        barras.isAppearanceLightStatusBars = false
        barras.isAppearanceLightNavigationBars = false
        onDispose {
            barras.isAppearanceLightStatusBars = !temaAtual.ehEscuro
            barras.isAppearanceLightNavigationBars = !temaAtual.ehEscuro
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(fundo)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        // Capa ocupando o topo e se dissolvendo no fundo.
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (capa != null) {
                Image(
                    bitmap = capa.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = destaque.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.Center).size(120.dp)
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.25f to Color.Transparent,
                        0.6f to Color.Transparent,
                        1f to fundo
                    )
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Botao(Icons.Filled.KeyboardArrowDown, "Fechar player", Color.White, onFechar)
                Botao(
                    if (favorita) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    if (favorita) "Remover das favoritas" else "Adicionar às favoritas",
                    Color.White,
                    onFavoritar
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                musica.titulo,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(musica.artista, color = secundaria, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(20.dp))
            BarraOnda(musica.id, progresso, destaque, onArrastarProgresso, onSoltarProgresso)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatarTempo(posicaoAtualMs), style = MaterialTheme.typography.labelMedium, color = secundaria)
                Text(formatarTempo(duracaoTotalMs), style = MaterialTheme.typography.labelMedium, color = secundaria)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Botao(Icons.Filled.Repeat, if (repetirFaixa) "Repetir: ligado" else "Repetir: desligado", if (repetirFaixa) destaque else secundaria, onRepetir)
                Botao(Icons.Filled.SkipPrevious, "Música anterior", Color.White, onAnterior, podeAnterior)
                FilledIconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.size(64.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.White, contentColor = Color.Black)
                ) {
                    Icon(
                        if (estaTocando) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (estaTocando) "Pausar" else "Tocar",
                        modifier = Modifier.size(34.dp)
                    )
                }
                Botao(Icons.Filled.SkipNext, "Próxima música", Color.White, onProxima, podeProxima)
                Botao(Icons.Filled.Shuffle, if (ordemAleatoria) "Aleatório: ligado" else "Aleatório: desligado", if (ordemAleatoria) destaque else secundaria, onAlternarAleatorio)
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Botao(Icons.Filled.Replay10, "Voltar 10 segundos", secundaria, onVoltar10s)
                // Velocidade: cada toque passa para a próxima.
                TextButton(onClick = {
                    val atual = VELOCIDADES_DISPONIVEIS.indexOf(velocidade)
                    onSelecionarVelocidade((atual + 1) % VELOCIDADES_DISPONIVEIS.size)
                }) {
                    Text(
                        "Velocidade ${velocidade.toString().removeSuffix(".0")}x",
                        color = if (velocidade != 1f) destaque else secundaria
                    )
                }
                Box {
                    TextButton(onClick = { menuTimer = true }) {
                        Text(
                            if (timerRestanteMs > 0) formatarTempo(timerRestanteMs.toInt()) else "Timer",
                            color = if (timerRestanteMs > 0) destaque else secundaria
                        )
                    }
                    DropdownMenu(expanded = menuTimer, onDismissRequest = { menuTimer = false }) {
                        listOf(0, 15, 30, 45, 60).forEach { minutos ->
                            DropdownMenuItem(
                                text = { Text(if (minutos == 0) "Desativado" else "$minutos minutos") },
                                onClick = {
                                    onDefinirTimer(minutos)
                                    menuTimer = false
                                }
                            )
                        }
                    }
                }
                Botao(Icons.Filled.Forward10, "Avançar 10 segundos", secundaria, onAvancar10s)
            }
        }
    }
}

@Composable
private fun Botao(
    icone: ImageVector,
    descricao: String,
    cor: Color,
    onClick: () -> Unit,
    ativo: Boolean = true
) {
    IconButton(onClick = onClick, enabled = ativo) {
        Icon(icone, contentDescription = descricao, tint = cor, modifier = Modifier.size(28.dp))
    }
}

/** Linha do tempo em formato de onda (decorativa: o desenho varia por faixa). */
@Composable
private fun BarraOnda(
    id: Long,
    progresso: Float,
    cor: Color,
    onArrastar: (Float) -> Unit,
    onSoltar: () -> Unit
) {
    val alturas = remember(id) {
        val sorteio = Random(id)
        List(48) { 0.2f + sorteio.nextFloat() * 0.8f }
    }
    val arrastar by rememberUpdatedState(onArrastar)
    val soltar by rememberUpdatedState(onSoltar)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = "Posição da música"
                progressBarRangeInfo = ProgressBarRangeInfo(progresso, 0f..1f)
                setProgress {
                    arrastar(it.coerceIn(0f, 1f))
                    soltar()
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { ponto ->
                    arrastar((ponto.x / size.width).coerceIn(0f, 1f))
                    soltar()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = { soltar() },
                    onDragCancel = { soltar() }
                ) { mudanca, _ ->
                    arrastar((mudanca.position.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        val passo = size.width / alturas.size
        alturas.forEachIndexed { i, fracao ->
            val altura = size.height * fracao
            drawRoundRect(
                color = if ((i + 0.5f) / alturas.size <= progresso) cor else Color.White.copy(alpha = 0.25f),
                topLeft = Offset(i * passo, (size.height - altura) / 2),
                size = Size(passo * 0.55f, altura),
                cornerRadius = CornerRadius(passo)
            )
        }
    }
}
