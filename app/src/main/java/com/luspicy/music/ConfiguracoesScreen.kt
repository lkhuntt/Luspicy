package com.luspicy.music

import android.content.Intent
import android.net.Uri

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

enum class SubTelaConfig(val titulo: String) {
    TEMAS("Temas"),
    REPRODUCAO("Reprodução"),
    PASTAS("Pastas"),
    OUTROS("Outros"),
    SUPORTE("Suporte")
}

@Composable
fun ConfiguracoesScreen(
    temaAtual: TemaApp,
    onSelecionarTema: (TemaApp) -> Unit,
    fadeAtivo: Boolean,
    onAlterarFadeAtivo: (Boolean) -> Unit,
    fadeSegundos: Int,
    onAlterarFadeSegundos: (Int) -> Unit,
    pastaFixa: Boolean,
    onAlterarPastaFixa: (Boolean) -> Unit,
    pastaSelecionada: String,
    pastasDisponiveis: List<PastaMusica>,
    onSelecionarPasta: (String) -> Unit,
    onAtualizarPastas: () -> Unit,
    subTelaAtual: SubTelaConfig?,
    onAlterarSubTela: (SubTelaConfig?) -> Unit
) {
    AnimatedContent(
        targetState = subTelaAtual,
        transitionSpec = {
            if (targetState != null && initialState == null) {
                (slideInHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetX = { it / 4 }
                ) + fadeIn(tween(180))).togetherWith(
                    fadeOut(tween(140))
                )
            } else {
                (slideInHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                    initialOffsetX = { -it / 5 }
                ) + fadeIn(tween(180))).togetherWith(
                    slideOutHorizontally(
                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                        targetOffsetX = { it / 4 }
                    ) + fadeOut(tween(140))
                )
            }
        },
        label = "navegacaoConfiguracoes"
    ) { tela ->
        when (tela) {
            null -> ConfiguracoesMenuPrincipal(
                temaAtual = temaAtual,
                fadeAtivo = fadeAtivo,
                fadeSegundos = fadeSegundos,
                pastaFixa = pastaFixa,
                pastaSelecionada = pastaSelecionada,
                onAbrirSubTela = { onAlterarSubTela(it) }
            )

            SubTelaConfig.TEMAS -> SubTelaTemas(
                temaAtual = temaAtual,
                onSelecionarTema = onSelecionarTema,
                onVoltar = { onAlterarSubTela(null) }
            )

            SubTelaConfig.REPRODUCAO -> SubTelaReproducao(
                fadeAtivo = fadeAtivo,
                onAlterarFadeAtivo = onAlterarFadeAtivo,
                fadeSegundos = fadeSegundos,
                onAlterarFadeSegundos = onAlterarFadeSegundos,
                onVoltar = { onAlterarSubTela(null) }
            )

            SubTelaConfig.PASTAS -> SubTelaPastas(
                pastaSelecionada = pastaSelecionada,
                pastasDisponiveis = pastasDisponiveis,
                onSelecionarPasta = onSelecionarPasta,
                onAtualizarPastas = onAtualizarPastas,
                onVoltar = { onAlterarSubTela(null) }
            )

            SubTelaConfig.OUTROS -> SubTelaOutros(
                pastaFixa = pastaFixa,
                onAlterarPastaFixa = onAlterarPastaFixa,
                onVoltar = { onAlterarSubTela(null) }
            )

            SubTelaConfig.SUPORTE -> SubTelaSuporte(
                onVoltar = { onAlterarSubTela(null) }
            )
        }
    }
}

@Composable
private fun ConfiguracoesMenuPrincipal(
    temaAtual: TemaApp,
    fadeAtivo: Boolean,
    fadeSegundos: Int,
    pastaFixa: Boolean,
    pastaSelecionada: String,
    onAbrirSubTela: (SubTelaConfig) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 176.dp)
    ) {
        Text(
            text = "Configurações",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Personalize aparência, reprodução e pastas do player",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        TituloSecaoSpotify("Aparência e Áudio")
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            ItemMenuSpotify(
                icone = Icons.Filled.Palette,
                titulo = "Temas",
                subtitulo = temaAtual.titulo,
                extraDireita = {
                    Row(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(temaAtual.corFundoPreview)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(temaAtual.corDestaquePreview)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                },
                onClick = { onAbrirSubTela(SubTelaConfig.TEMAS) }
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            ItemMenuSpotify(
                icone = Icons.Filled.GraphicEq,
                titulo = "Reprodução",
                subtitulo = if (fadeAtivo) {
                    "Fade entre músicas • ${fadeSegundos}s"
                } else {
                    "Fade entre músicas desativado"
                },
                onClick = { onAbrirSubTela(SubTelaConfig.REPRODUCAO) }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        TituloSecaoSpotify("Biblioteca e Preferências")
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            ItemMenuSpotify(
                icone = Icons.Filled.Folder,
                titulo = "Pastas",
                subtitulo = "Pasta ativa: $pastaSelecionada",
                onClick = { onAbrirSubTela(SubTelaConfig.PASTAS) }
            )

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            ItemMenuSpotify(
                icone = Icons.Filled.Tune,
                titulo = "Outros",
                subtitulo = if (pastaFixa) {
                    "Fixar pasta ao abrir • Ativado"
                } else {
                    "Fixar pasta ao abrir • Desativado"
                },
                onClick = { onAbrirSubTela(SubTelaConfig.OUTROS) }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        TituloSecaoSpotify("Ajuda")
        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            ItemMenuSpotify(
                icone = Icons.AutoMirrored.Filled.HelpOutline,
                titulo = "Suporte",
                subtitulo = "Versão, contato e perguntas frequentes",
                onClick = { onAbrirSubTela(SubTelaConfig.SUPORTE) }
            )
        }
    }
}

@Composable
private fun TituloSecaoSpotify(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun ItemMenuSpotify(
    icone: ImageVector,
    titulo: String,
    subtitulo: String,
    extraDireita: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitulo,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (extraDireita != null) {
            Spacer(modifier = Modifier.width(8.dp))
            extraDireita()
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Abrir $titulo",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CabecalhoSubTelaConfig(
    titulo: String,
    onVoltar: () -> Unit,
    acaoDireita: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onVoltar) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar"
            )
        }

        Text(
            text = titulo,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (acaoDireita != null) {
            acaoDireita()
        }
    }
}

@Composable
private fun SubTelaTemas(
    temaAtual: TemaApp,
    onSelecionarTema: (TemaApp) -> Unit,
    onVoltar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 176.dp)
    ) {
        CabecalhoSubTelaConfig(
            titulo = SubTelaConfig.TEMAS.titulo,
            onVoltar = onVoltar
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Escolha a aparência do Luspicy",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                TemaApp.entries.forEachIndexed { idx, tema ->
                    val selecionado = tema == temaAtual
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelecionarTema(tema) }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.5.dp,
                                    color = if (selecionado) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape
                                )
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(tema.corFundoPreview)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(tema.corDestaquePreview)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tema.titulo,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Medium
                            )
                            Text(
                                text = tema.descricao,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        RadioButton(
                            selected = selecionado,
                            onClick = null
                        )
                    }
                    if (idx < TemaApp.entries.lastIndex) {
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun SubTelaReproducao(
    fadeAtivo: Boolean,
    onAlterarFadeAtivo: (Boolean) -> Unit,
    fadeSegundos: Int,
    onAlterarFadeSegundos: (Int) -> Unit,
    onVoltar: () -> Unit
) {
    val opcoesRapidas = listOf(2, 5, 8, 12)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 176.dp)
    ) {
        CabecalhoSubTelaConfig(
            titulo = SubTelaConfig.REPRODUCAO.titulo,
            onVoltar = onVoltar
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Transição e áudio entre faixas",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onAlterarFadeAtivo(!fadeAtivo) }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fade entre as músicas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Suaviza o fim da música atual enquanto a próxima começa",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = fadeAtivo,
                    onCheckedChange = onAlterarFadeAtivo
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .alpha(if (fadeAtivo) 1f else 0.55f)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Duração do fade",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (fadeAtivo) {
                                "Transição automática de $fadeSegundos segundos"
                            } else {
                                "Ative o fade acima para usar a transição"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (fadeAtivo) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${fadeSegundos}s",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (fadeAtivo) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Slider(
                    value = fadeSegundos.toFloat(),
                    onValueChange = { valor ->
                        val segundos = valor.roundToInt().coerceIn(1, 12)
                        if (segundos != fadeSegundos) {
                            onAlterarFadeSegundos(segundos)
                        }
                    },
                    enabled = fadeAtivo,
                    valueRange = 1f..12f,
                    steps = 10,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outline
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "1s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "6s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "12s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    opcoesRapidas.forEach { segundos ->
                        val selecionado = fadeSegundos == segundos
                        FilterChip(
                            selected = selecionado,
                            onClick = { onAlterarFadeSegundos(segundos) },
                            enabled = fadeAtivo,
                            label = {
                                Text(
                                    text = "${segundos}s",
                                    fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubTelaPastas(
    pastaSelecionada: String,
    pastasDisponiveis: List<PastaMusica>,
    onSelecionarPasta: (String) -> Unit,
    onAtualizarPastas: () -> Unit,
    onVoltar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 176.dp)
    ) {
        CabecalhoSubTelaConfig(
            titulo = SubTelaConfig.PASTAS.titulo,
            onVoltar = onVoltar,
            acaoDireita = {
                OutlinedButton(
                    onClick = onAtualizarPastas,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Atualizar")
                }
            }
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Pasta atual: $pastaSelecionada",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (pastasDisponiveis.isEmpty()) {
                    Text(
                        text = "Nenhuma pasta com áudio encontrada no armazenamento.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp)
                    )
                } else {
                    pastasDisponiveis.forEachIndexed { idx, pasta ->
                        val ativa = pasta.caminhoRelativo == pastaSelecionada
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (ativa) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .clickable { onSelecionarPasta(pasta.caminhoRelativo) }
                                .padding(vertical = 12.dp, horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pasta.caminhoRelativo,
                                    fontWeight = if (ativa) FontWeight.Bold else FontWeight.Normal,
                                    color = if (ativa) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (ativa) {
                                        "${pasta.quantidade} músicas • Pasta selecionada"
                                    } else {
                                        "${pasta.quantidade} músicas • Toque para definir"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ativa) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            if (ativa) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Pasta selecionada",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        if (idx < pastasDisponiveis.lastIndex) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubTelaOutros(
    pastaFixa: Boolean,
    onAlterarPastaFixa: (Boolean) -> Unit,
    onVoltar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 176.dp)
    ) {
        CabecalhoSubTelaConfig(
            titulo = SubTelaConfig.OUTROS.titulo,
            onVoltar = onVoltar
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = "Comportamento ao iniciar e preferências gerais",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onAlterarPastaFixa(!pastaFixa) }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fixar pasta ao abrir",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (pastaFixa) {
                            "Ativado • O app abrirá sempre na pasta escolhida"
                        } else {
                            "Desativado • Abre sempre na pasta padrão"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = pastaFixa,
                    onCheckedChange = onAlterarPastaFixa
                )
            }
        }
    }
}

@Composable
private fun SubTelaSuporte(
    onVoltar: () -> Unit
) {
    val context = LocalContext.current

    // Versão lida do próprio app instalado, sem número fixo no código.
    val versaoApp = remember {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "—"
    }

    fun abrirLink(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 176.dp)
    ) {
        CabecalhoSubTelaConfig(
            titulo = SubTelaConfig.SUPORTE.titulo,
            onVoltar = onVoltar
        )

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            // Sobre o app
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(16.dp)
            ) {
                Text(
                    text = "Luspicy Player",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Versão $versaoApp",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tocador de músicas offline: suas faixas ficam no aparelho e tocam sem internet, inclusive em segundo plano.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            TituloSecaoSpotify("Dúvidas, Sugestões, Reclamações e Suporte")
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                ItemSuporteLink(
                    titulo = "Instagram do app",
                    subtitulo = "@appsluspicy",
                    onClick = { abrirLink("https://instagram.com/appsluspicy") }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ItemSuporteLink(
                    titulo = "Instagram de Vinicius",
                    subtitulo = "@_lk.vini",
                    onClick = { abrirLink("https://instagram.com/_lk.vini") }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ItemSuporteLink(
                    titulo = "Instagram de Weslley Miranda",
                    subtitulo = "@weslleymirandadev",
                    onClick = { abrirLink("https://www.instagram.com/weslleymirandadev/") }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                ItemSuporteLink(
                    titulo = "E-mail de Weslley Miranda",
                    subtitulo = "contato@weslleymiranda.dev",
                    onClick = { abrirLink("mailto:contato@weslleymiranda.dev") }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            TituloSecaoSpotify("Perguntas frequentes")
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                ItemFaqSuporte(
                    pergunta = "Por que minhas músicas não aparecem?",
                    resposta = "Confira se o app tem permissão de acesso às músicas e se a pasta certa está selecionada em Configurações > Pastas. As faixas precisam estar salvas no aparelho."
                )
                HorizontalDivider()
                ItemFaqSuporte(
                    pergunta = "A música continua tocando fora do app?",
                    resposta = "Sim. Ao sair do app ou apagar a tela, a reprodução continua e aparece uma notificação com controles de pausar, anterior e próxima. Toque na notificação para voltar ao player."
                )
                HorizontalDivider()
                ItemFaqSuporte(
                    pergunta = "Não aparece a notificação com os controles. E agora?",
                    resposta = "No Android 13 ou mais novo, o app pede permissão de notificação ao dar o primeiro play. Se ela foi negada, libere em Configurações do Android > Apps > Luspicy > Notificações."
                )
                HorizontalDivider()
                ItemFaqSuporte(
                    pergunta = "O que acontece se eu desconectar o fone?",
                    resposta = "A música pausa automaticamente, para não continuar tocando no alto-falante. Ao reconectar o fone, é só dar play de novo."
                )
                HorizontalDivider()
                ItemFaqSuporte(
                    pergunta = "Como acho uma música rápido?",
                    resposta = "Use a barra de pesquisa no topo da lista de músicas: ela busca por título e artista, sem se importar com acentos."
                )
                HorizontalDivider()
                ItemFaqSuporte(
                    pergunta = "Como troco a aparência do app?",
                    resposta = "Em Configurações > Temas você escolhe entre os temas disponíveis. A escolha fica salva para a próxima vez que abrir o app."
                )
            }
        }
    }
}

@Composable
private fun ItemSuporteLink(
    titulo: String,
    subtitulo: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitulo,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Abrir $titulo",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ItemFaqSuporte(
    pergunta: String,
    resposta: String
) {
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Text(
            text = pergunta,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = resposta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
