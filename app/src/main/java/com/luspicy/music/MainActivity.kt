package com.luspicy.music

import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

private const val PREFS_NOME = "luspicy_prefs"
private const val CHAVE_PASTA = "pasta_selecionada"
private const val CHAVE_PASTA_FIXA = "pasta_fixa"
private const val CHAVE_TEMA = "tema_app"
private const val CHAVE_FADE_ATIVO = "fade_ativo"
private const val CHAVE_FADE_SEGUNDOS = "fade_segundos"
private const val PASTA_PADRAO = "snaptube/SnapTube Audio/"

enum class TemaApp(
    val id: String,
    val titulo: String,
    val descricao: String,
    val ehEscuro: Boolean,
    val corFundoPreview: Color,
    val corDestaquePreview: Color
) {
    PRETO_BRANCO(
        id = "preto_branco",
        titulo = "Preto e Branco",
        descricao = "Modo escuro • Preto com detalhes em branco",
        ehEscuro = true,
        corFundoPreview = Color(0xFF09090B),
        corDestaquePreview = Color(0xFFFFFFFF)
    ),
    AMARELO_BRANCO(
        id = "amarelo_branco",
        titulo = "Amarelo e Branco",
        descricao = "Modo claro • Branco com destaque amarelo",
        ehEscuro = false,
        corFundoPreview = Color(0xFFFFFFFF),
        corDestaquePreview = Color(0xFFFFD600)
    ),
    AMARELO_PRETO(
        id = "amarelo_preto",
        titulo = "Amarelo e Preto",
        descricao = "Modo escuro • Preto com destaque amarelo",
        ehEscuro = true,
        corFundoPreview = Color(0xFF0A0A0C),
        corDestaquePreview = Color(0xFFFFD600)
    ),
    PIMENTA(
        id = "pimenta",
        titulo = "Pimenta",
        descricao = "Modo escuro • Preto com destaque vermelho pimenta",
        ehEscuro = true,
        corFundoPreview = Color(0xFF121212),
        corDestaquePreview = Color(0xFFE63946)
    ),
    OCEANO(
        id = "oceano",
        titulo = "Oceano",
        descricao = "Modo claro • Branco azulado com destaque azul",
        ehEscuro = false,
        corFundoPreview = Color(0xFFF4F8FB),
        corDestaquePreview = Color(0xFF0077B6)
    ),
    ROXO_NOTURNO(
        id = "roxo_noturno",
        titulo = "Roxo noturno",
        descricao = "Modo escuro • Roxo profundo com destaque violeta",
        ehEscuro = true,
        corFundoPreview = Color(0xFF171321),
        corDestaquePreview = Color(0xFF9D6BFF)
    ),
    DARK_GHOST(
        id = "dark_ghost",
        titulo = "Dark Ghost",
        descricao = "Preto puro e preto fosco com detalhes em bordô",
        ehEscuro = true,
        corFundoPreview = Color(0xFF000000),
        corDestaquePreview = Color(0xFF5F0027)
    ),
    AZUL_CLARO(
        id = "azul_claro",
        titulo = "Azul Claro",
        descricao = "Modo claro • Branco com destaque azul vibrante",
        ehEscuro = false,
        corFundoPreview = Color(0xFFF0F4F8),
        corDestaquePreview = Color(0xFF0066CC)
    ),
    AZUL_ESCURO(
        id = "azul_escuro",
        titulo = "Azul Escuro",
        descricao = "Modo escuro • Azul profundo com destaque azul elétrico",
        ehEscuro = true,
        corFundoPreview = Color(0xFF0A1128),
        corDestaquePreview = Color(0xFF3385FF)
    ),
    ROSA_CLARO(
        id = "rosa_claro",
        titulo = "Rosa Claro",
        descricao = "Modo claro • Branco rosado com destaque rosa",
        ehEscuro = false,
        corFundoPreview = Color(0xFFFFF5F8),
        corDestaquePreview = Color(0xFFE91E63)
    ),
    ROSA_ESCURO(
        id = "rosa_escuro",
        titulo = "Rosa Escuro",
        descricao = "Modo escuro • Preto com destaque rosa choque",
        ehEscuro = true,
        corFundoPreview = Color(0xFF120C10),
        corDestaquePreview = Color(0xFFFF4081)
    ),
    LARANJA_CLARO(
        id = "laranja_claro",
        titulo = "Laranja Claro",
        descricao = "Modo claro • Branco com destaque laranja",
        ehEscuro = false,
        corFundoPreview = Color(0xFFFFFAF5),
        corDestaquePreview = Color(0xFFFF6F00)
    ),
    LARANJA_ESCURO(
        id = "laranja_escuro",
        titulo = "Laranja Escuro",
        descricao = "Modo escuro • Preto com destaque laranja fogo",
        ehEscuro = true,
        corFundoPreview = Color(0xFF140D08),
        corDestaquePreview = Color(0xFFFF9100)
    ),
    TERRA(
        id = "terra",
        titulo = "Terra",
        descricao = "Modo escuro • Preto puro com destaque verde terra (#30503A)",
        ehEscuro = true,
        corFundoPreview = Color(0xFF000000),
        corDestaquePreview = Color(0xFF30503A)
    );

    companion object {
        fun porId(id: String?): TemaApp = entries.firstOrNull { it.id == id } ?: PRETO_BRANCO
    }
}

data class MusicaLocal(
    val id: Long,
    val titulo: String,
    val artista: String,
    val duracaoMs: Int,
    val pastaRelativa: String,
    val uri: Uri,
    val album: String = "Álbum desconhecido"
)

data class PastaMusica(
    val caminhoRelativo: String,
    val quantidade: Int
)

private val TemaPretoBranco = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF09090B),
    primaryContainer = Color(0xFF27272D),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFD4D4D8),
    onSecondary = Color(0xFF09090B),
    secondaryContainer = Color(0xFF232329),
    onSecondaryContainer = Color(0xFFF4F4F5),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF4F4F5),
    surface = Color(0xFF0B0B0C),
    onSurface = Color(0xFFF4F4F5),
    surfaceVariant = Color(0xFF1C1C21),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF2E2E36),
    outlineVariant = Color(0xFF27272E)
)

private val TemaAmareloBranco = lightColorScheme(
    primary = Color(0xFFFFD600),
    onPrimary = Color(0xFF141414),
    primaryContainer = Color(0xFFFFF3B0),
    onPrimaryContainer = Color(0xFF1A1500),
    secondary = Color(0xFFE6BE00),
    onSecondary = Color(0xFF141414),
    secondaryContainer = Color(0xFFFFF6CC),
    onSecondaryContainer = Color(0xFF1A1500),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF141416),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141416),
    surfaceVariant = Color(0xFFF2F2F5),
    onSurfaceVariant = Color(0xFF5A5A64),
    outline = Color(0xFFE2E2E8),
    outlineVariant = Color(0xFFE6E6EC)
)

private val TemaAmareloPreto = darkColorScheme(
    primary = Color(0xFFFFD600),
    onPrimary = Color(0xFF0E0E10),
    primaryContainer = Color(0xFF332B00),
    onPrimaryContainer = Color(0xFFFFE666),
    secondary = Color(0xFFFFE033),
    onSecondary = Color(0xFF0E0E10),
    secondaryContainer = Color(0xFF26210B),
    onSecondaryContainer = Color(0xFFFFE666),
    background = Color(0xFF0A0A0C),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF121216),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF1B1B21),
    onSurfaceVariant = Color(0xFFA8A8B3),
    outline = Color(0xFF2E2E38),
    outlineVariant = Color(0xFF25252D)
)

private val TemaPimenta = darkColorScheme(
    primary = Color(0xFFE63946),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF3A1216),
    onPrimaryContainer = Color(0xFFFFB3BA),
    secondary = Color(0xFFFF8A94),
    onSecondary = Color(0xFF2B0508),
    secondaryContainer = Color(0xFF2E1A1C),
    onSecondaryContainer = Color(0xFFFFD7DA),
    background = Color(0xFF121212),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF262626),
    onSurfaceVariant = Color(0xFFB3B3B3),
    outline = Color(0xFF3A3A3A),
    outlineVariant = Color(0xFF2E2E2E)
)

private val TemaOceano = lightColorScheme(
    primary = Color(0xFF0077B6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6EEF9),
    onPrimaryContainer = Color(0xFF06324A),
    secondary = Color(0xFF0096C7),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0F2FA),
    onSecondaryContainer = Color(0xFF06324A),
    background = Color(0xFFF4F8FB),
    onBackground = Color(0xFF102A43),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF102A43),
    surfaceVariant = Color(0xFFE3EEF5),
    onSurfaceVariant = Color(0xFF486581),
    outline = Color(0xFFBCCCDC),
    outlineVariant = Color(0xFFD9E6F0)
)

private val TemaRoxoNoturno = darkColorScheme(
    primary = Color(0xFF9D6BFF),
    onPrimary = Color(0xFF1B1030),
    primaryContainer = Color(0xFF35245C),
    onPrimaryContainer = Color(0xFFDCCBFF),
    secondary = Color(0xFFB79CFF),
    onSecondary = Color(0xFF241543),
    secondaryContainer = Color(0xFF2C2147),
    onSecondaryContainer = Color(0xFFE4D9FF),
    background = Color(0xFF171321),
    onBackground = Color(0xFFF5F0FF),
    surface = Color(0xFF241C36),
    onSurface = Color(0xFFF5F0FF),
    surfaceVariant = Color(0xFF2E2447),
    onSurfaceVariant = Color(0xFFC4B5E3),
    outline = Color(0xFF453763),
    outlineVariant = Color(0xFF382C55)
)

// Preto puro no fundo, preto fosco nos cartões e bordô nos destaques.
private val TemaDarkGhost = darkColorScheme(
    primary = Color(0xFFB0436A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF5F0027),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFF9C4A63),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF691B37),
    onSecondaryContainer = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF1A1A1A),
    onSurfaceVariant = Color(0xFFA6A6A6),
    outline = Color(0xFF5F0027),
    outlineVariant = Color(0xFF2A2A2A)
)

private val TemaAzulClaro = lightColorScheme(
    primary = Color(0xFF0066CC),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6EEF9),
    onPrimaryContainer = Color(0xFF002244),
    secondary = Color(0xFF0088CC),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0F2FA),
    onSecondaryContainer = Color(0xFF002244),
    background = Color(0xFFF0F4F8),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0)
)

private val TemaAzulEscuro = darkColorScheme(
    primary = Color(0xFF3385FF),
    onPrimary = Color(0xFF0A1128),
    primaryContainer = Color(0xFF0D2554),
    onPrimaryContainer = Color(0xFFD6EEF9),
    secondary = Color(0xFF66A3FF),
    onSecondary = Color(0xFF0A1128),
    secondaryContainer = Color(0xFF162A52),
    onSecondaryContainer = Color(0xFFE0F2FA),
    background = Color(0xFF0A1128),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111C3A),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1B2A4E),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF2E4372),
    outlineVariant = Color(0xFF1E335C)
)

private val TemaRosaClaro = lightColorScheme(
    primary = Color(0xFFE91E63),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD9E4),
    onPrimaryContainer = Color(0xFF3B071A),
    secondary = Color(0xFFC2185B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9E4),
    onSecondaryContainer = Color(0xFF3B071A),
    background = Color(0xFFFFF5F8),
    onBackground = Color(0xFF2B1620),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2B1620),
    surfaceVariant = Color(0xFFFCE4EC),
    onSurfaceVariant = Color(0xFF7B5262),
    outline = Color(0xFFE0B0C4),
    outlineVariant = Color(0xFFF5D6E3)
)

private val TemaRosaEscuro = darkColorScheme(
    primary = Color(0xFFFF4081),
    onPrimary = Color(0xFF120C10),
    primaryContainer = Color(0xFF520023),
    onPrimaryContainer = Color(0xFFFFD9E4),
    secondary = Color(0xFFFF6699),
    onSecondary = Color(0xFF120C10),
    secondaryContainer = Color(0xFF471328),
    onSecondaryContainer = Color(0xFFFFD9E4),
    background = Color(0xFF120C10),
    onBackground = Color(0xFFFCE4EC),
    surface = Color(0xFF1A1217),
    onSurface = Color(0xFFFCE4EC),
    surfaceVariant = Color(0xFF261923),
    onSurfaceVariant = Color(0xFFD1A1B4),
    outline = Color(0xFF6B2440),
    outlineVariant = Color(0xFF421828)
)

private val TemaLaranjaClaro = lightColorScheme(
    primary = Color(0xFFFF6F00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE0B2),
    onPrimaryContainer = Color(0xFF331400),
    secondary = Color(0xFFF57C00),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE0B2),
    onSecondaryContainer = Color(0xFF331400),
    background = Color(0xFFFFFAF5),
    onBackground = Color(0xFF2C180B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF2C180B),
    surfaceVariant = Color(0xFFFFEBD6),
    onSurfaceVariant = Color(0xFF8C5E3C),
    outline = Color(0xFFE8C2A0),
    outlineVariant = Color(0xFFF7DEC8)
)

private val TemaLaranjaEscuro = darkColorScheme(
    primary = Color(0xFFFF9100),
    onPrimary = Color(0xFF140D08),
    primaryContainer = Color(0xFF522800),
    onPrimaryContainer = Color(0xFFFFE0B2),
    secondary = Color(0xFFFFAB40),
    onSecondary = Color(0xFF140D08),
    secondaryContainer = Color(0xFF472300),
    onSecondaryContainer = Color(0xFFFFE0B2),
    background = Color(0xFF140D08),
    onBackground = Color(0xFFFFEBD6),
    surface = Color(0xFF1F140D),
    onSurface = Color(0xFFFFEBD6),
    surfaceVariant = Color(0xFF2E1C12),
    onSurfaceVariant = Color(0xFFD6B094),
    outline = Color(0xFF703A08),
    outlineVariant = Color(0xFF422104)
)

private val TemaTerra = darkColorScheme(
    primary = Color(0xFF30503A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1E3626),
    onPrimaryContainer = Color(0xFFD4EAD9),
    secondary = Color(0xFF4E8962),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF16221A),
    onSecondaryContainer = Color(0xFFD4EAD9),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE8EFEA),
    surface = Color(0xFF0D1410),
    onSurface = Color(0xFFE8EFEA),
    surfaceVariant = Color(0xFF16221A),
    onSurfaceVariant = Color(0xFFA3B8A9),
    outline = Color(0xFF30503A),
    outlineVariant = Color(0xFF1C2C21)
)

private fun esquemaCoresPara(tema: TemaApp) = when (tema) {
    TemaApp.PRETO_BRANCO -> TemaPretoBranco
    TemaApp.AMARELO_BRANCO -> TemaAmareloBranco
    TemaApp.AMARELO_PRETO -> TemaAmareloPreto
    TemaApp.PIMENTA -> TemaPimenta
    TemaApp.OCEANO -> TemaOceano
    TemaApp.ROXO_NOTURNO -> TemaRoxoNoturno
    TemaApp.DARK_GHOST -> TemaDarkGhost
    TemaApp.AZUL_CLARO -> TemaAzulClaro
    TemaApp.AZUL_ESCURO -> TemaAzulEscuro
    TemaApp.ROSA_CLARO -> TemaRosaClaro
    TemaApp.ROSA_ESCURO -> TemaRosaEscuro
    TemaApp.LARANJA_CLARO -> TemaLaranjaClaro
    TemaApp.LARANJA_ESCURO -> TemaLaranjaEscuro
    TemaApp.TERRA -> TemaTerra
}

private fun lerPastaSalva(context: Context): String {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    return prefs.getString(CHAVE_PASTA, PASTA_PADRAO) ?: PASTA_PADRAO
}

private fun salvarPastaPreferida(context: Context, pasta: String) {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    prefs.edit { putString(CHAVE_PASTA, pasta) }
}

private fun lerPastaFixa(context: Context): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    return prefs.getBoolean(CHAVE_PASTA_FIXA, false)
}

private fun salvarPastaFixa(context: Context, fixa: Boolean) {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    prefs.edit { putBoolean(CHAVE_PASTA_FIXA, fixa) }
}

private fun lerTemaSalvo(context: Context): TemaApp {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    return TemaApp.porId(prefs.getString(CHAVE_TEMA, TemaApp.PRETO_BRANCO.id))
}

private fun salvarTemaPreferido(context: Context, tema: TemaApp) {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    prefs.edit { putString(CHAVE_TEMA, tema.id) }
}

fun lerFadeAtivo(context: Context): Boolean {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    return prefs.getBoolean(CHAVE_FADE_ATIVO, false)
}

private fun salvarFadeAtivo(context: Context, ativo: Boolean) {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    prefs.edit { putBoolean(CHAVE_FADE_ATIVO, ativo) }
}

fun lerFadeSegundos(context: Context): Int {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    return prefs.getInt(CHAVE_FADE_SEGUNDOS, 5).coerceIn(1, 12)
}

private fun salvarFadeSegundos(context: Context, segundos: Int) {
    val prefs = context.getSharedPreferences(PREFS_NOME, Context.MODE_PRIVATE)
    prefs.edit { putInt(CHAVE_FADE_SEGUNDOS, segundos.coerceIn(1, 12)) }
}

class MainActivity : ComponentActivity() {

    // Verdadeiro quando o app é aberto pelo toque na notificação de reprodução.
    private var abrirPlayerSolicitado by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        abrirPlayerSolicitado =
            intent?.getBooleanExtra(MusicPlaybackService.EXTRA_ABRIR_PLAYER, false) == true
        setContent {
            val context = LocalContext.current
            var temaAtual by remember { mutableStateOf(lerTemaSalvo(context)) }

            LaunchedEffect(temaAtual) {
                enableEdgeToEdge(
                    statusBarStyle = if (temaAtual.ehEscuro) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (temaAtual.ehEscuro) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            MaterialTheme(
                colorScheme = esquemaCoresPara(temaAtual)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppPrincipal(
                        abrirPlayerSolicitado = abrirPlayerSolicitado,
                        onConsumirAberturaPlayer = { abrirPlayerSolicitado = false },
                        temaAtual = temaAtual,
                        onSelecionarTema = { novoTema ->
                            temaAtual = novoTema
                            salvarTemaPreferido(context, novoTema)
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(MusicPlaybackService.EXTRA_ABRIR_PLAYER, false)) {
            abrirPlayerSolicitado = true
        }
    }
}

@Composable
fun AppPrincipal(
    abrirPlayerSolicitado: Boolean,
    onConsumirAberturaPlayer: () -> Unit,
    temaAtual: TemaApp,
    onSelecionarTema: (TemaApp) -> Unit
) {
    val context = LocalContext.current

    // Boot só na abertura do app (não repete ao girar a tela nem pela notificação).
    var mostrarBoot by rememberSaveable { mutableStateOf(!abrirPlayerSolicitado) }
    val permissaoNecessaria = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var temPermissao by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permissaoNecessaria) ==
                    PackageManager.PERMISSION_GRANTED
        )
    }

    val scope = rememberCoroutineScope()
    var abaSelecionada by remember { mutableIntStateOf(0) }
    var subTelaConfig by remember { mutableStateOf<SubTelaConfig?>(null) }
    var todasMusicas by remember { mutableStateOf<List<MusicaLocal>>(emptyList()) }
    var carregandoMusicas by remember { mutableStateOf(false) }
    var pastaFixa by remember { mutableStateOf(lerPastaFixa(context)) }
    var pastaSelecionada by remember {
        mutableStateOf(
            if (pastaFixa) lerPastaSalva(context) else PASTA_PADRAO
        )
    }
    var fadeAtivo by remember { mutableStateOf(lerFadeAtivo(context)) }
    var fadeSegundos by remember { mutableIntStateOf(lerFadeSegundos(context)) }
    var telaCheiaAberta by remember { mutableStateOf(false) }
    var favoritas by remember { mutableStateOf(lerFavoritas(context)) }
    var grupo by rememberSaveable { mutableStateOf<String?>(null) }
    var ordenacao by remember { mutableStateOf(lerOrdenacao(context)) }
    // Sem pasta fixada, "Músicas" mostra a biblioteca inteira.
    val filaExibida = grupo ?: if (pastaFixa) "pasta:$pastaSelecionada" else "todas"
    fun alternarFavorita(id: Long) {
        favoritas = if (id in favoritas) favoritas - id else favoritas + id
        salvarFavoritas(context, favoritas)
    }

    // Fonte única do estado de reprodução: o ControladorReproducao, que vive
    // fora da Activity junto do serviço em primeiro plano. É isso que faz a
    // música continuar em segundo plano, com notificação, e a tela mostrar
    // sempre o mesmo estado ao voltar para o app. Nada de MediaPlayer aqui.
    val estadoReproducao by ControladorReproducao.estado.collectAsState()
    val musicaAtual = estadoReproducao.musicaAtual
    val estaTocando = estadoReproducao.estaTocando
    val repetirFaixa = estadoReproducao.repetirFaixa
    val ordemAleatoria = estadoReproducao.ordemAleatoria
    val velocidadeAtual = estadoReproducao.velocidadeAtual
    val progresso = estadoReproducao.progresso
    val posicaoAtualMs = estadoReproducao.posicaoAtualMs
    val duracaoTotalMs = estadoReproducao.duracaoTotalMs
    val capaAlbum = estadoReproducao.capaAlbum
    val corDestaqueCapa = estadoReproducao.corDestaqueCapa

    val launcherPermissao = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedida ->
        temPermissao = concedida
    }

    // Permissão de notificação (Android 13+): sem ela, a notificação de mídia
    // com os controles pode não aparecer na barra, mesmo com a música tocando
    // em segundo plano. Pedimos na primeira vez que a pessoa dá play.
    val launcherNotificacao = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Se negar, a reprodução continua normalmente; só a notificação
        // fica limitada até a pessoa liberar nas configurações do Android.
    }

    fun garantirPermissaoNotificacao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            launcherNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        ControladorReproducao.inicializar(context)
    }

    LaunchedEffect(fadeAtivo, fadeSegundos) {
        ControladorReproducao.atualizarConfigFade(fadeAtivo, fadeSegundos)
    }

    // A consulta ao MediaStore roda fora da thread principal (ver
    // buscarTodasMusicas), com estado de carregamento para a tela.
    LaunchedEffect(temPermissao) {
        if (temPermissao) {
            carregandoMusicas = true
            try {
                todasMusicas = buscarTodasMusicas(context)
            } finally {
                carregandoMusicas = false
            }
        }
    }

    val pastasDisponiveis = remember(todasMusicas) {
        todasMusicas
            .groupBy { it.pastaRelativa }
            .map { (pasta, faixas) ->
                PastaMusica(
                    caminhoRelativo = pasta,
                    quantidade = faixas.size
                )
            }
            .sortedBy { it.caminhoRelativo.lowercase(Locale.getDefault()) }
    }

    val musicasDaPasta = remember(todasMusicas, filaExibida, favoritas, ordenacao) {
        ordenacao.aplicar(
            todasMusicas.filter {
                filaExibida == "todas" || pertenceAoGrupo(it, filaExibida, favoritas)
            }
        )
    }

    // Sem pasta fixada e com a pasta padrão vazia: abre a que tem mais músicas.
    LaunchedEffect(todasMusicas) {
        if (!pastaFixa && todasMusicas.none { it.pastaRelativa == pastaSelecionada }) {
            todasMusicas.groupBy { it.pastaRelativa }
                .maxByOrNull { it.value.size }
                ?.let { pastaSelecionada = it.key }
        }
    }

    // Mantém a fila do controlador em sincronia com a pasta exibida, sem
    // interromper uma reprodução que esteja tocando de outra pasta.
    LaunchedEffect(filaExibida, musicasDaPasta, carregandoMusicas, temPermissao) {
        if (temPermissao && !carregandoMusicas) {
            ControladorReproducao.atualizarListaDaPasta(filaExibida, musicasDaPasta)
        }
    }

    // Toque na notificação: volta para o app já com o player em tela cheia.
    LaunchedEffect(abrirPlayerSolicitado, musicaAtual?.id) {
        if (abrirPlayerSolicitado && musicaAtual != null) {
            telaCheiaAberta = true
            onConsumirAberturaPlayer()
        }
    }

    fun tocarMusicaNoIndice(novoIndice: Int, abrirTelaCheia: Boolean = true) {
        if (musicasDaPasta.getOrNull(novoIndice) == null) return
        garantirPermissaoNotificacao()
        val filaAtual = ControladorReproducao.estado.value
        val filaEhDaPastaExibida = filaAtual.pastaAtual == filaExibida &&
            filaAtual.musicasDaPasta.map { it.id } == musicasDaPasta.map { it.id }
        if (!filaEhDaPastaExibida) {
            ControladorReproducao.trocarPasta(
                filaExibida,
                musicasDaPasta,
                forcar = true
            )
        }
        ControladorReproducao.tocarMusicaNoIndice(novoIndice)
        if (abrirTelaCheia) {
            telaCheiaAberta = true
        }
    }

    fun alternarPlayPause() {
        if (!estaTocando) {
            garantirPermissaoNotificacao()
        }
        ControladorReproducao.alternarPlayPause()
    }

    fun selecionarPasta(novaPasta: String) {
        grupo = "pasta:$novaPasta"
        if (novaPasta == pastaSelecionada) return
        salvarPastaPreferida(context, novaPasta)
        ControladorReproducao.trocarPasta(
            novaPasta,
            todasMusicas.filter { it.pastaRelativa == novaPasta }
        )
        telaCheiaAberta = false
        pastaSelecionada = novaPasta
    }

    fun atualizarPastas() {
        scope.launch {
            carregandoMusicas = true
            try {
                todasMusicas = buscarTodasMusicas(context)
            } finally {
                carregandoMusicas = false
            }
        }
    }

    BackHandler(enabled = telaCheiaAberta) {
        telaCheiaAberta = false
    }

    BackHandler(enabled = !telaCheiaAberta && abaSelecionada == 1 && subTelaConfig != null) {
        subTelaConfig = null
    }

    BackHandler(enabled = !telaCheiaAberta && abaSelecionada == 0 && grupo != null) {
        grupo = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            if (!temPermissao) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 96.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Permita o acesso às músicas para listar suas pastas e faixas.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { launcherPermissao.launch(permissaoNecessaria) }) {
                        Text("Permitir acesso às músicas")
                    }
                }
            } else if (abaSelecionada == 0) {
                Biblioteca(
                    todas = todasMusicas,
                    lista = musicasDaPasta,
                    grupo = grupo,
                    onGrupo = { grupo = it },
                    favoritas = favoritas,
                    onFavoritar = { alternarFavorita(it) },
                    idAtual = musicaAtual?.id,
                    carregando = carregandoMusicas,
                    ordenacao = ordenacao,
                    onOrdenar = {
                        ordenacao = it
                        salvarOrdenacao(context, it)
                    },
                    onTocar = { tocarMusicaNoIndice(it) },
                    onAleatorio = {
                        if (musicasDaPasta.isNotEmpty()) {
                            if (!ordemAleatoria) ControladorReproducao.alternarAleatorio()
                            tocarMusicaNoIndice(musicasDaPasta.indices.random())
                        }
                    }
                )
            } else {
                ConfiguracoesScreen(
                    temaAtual = temaAtual,
                    onSelecionarTema = onSelecionarTema,
                    fadeAtivo = fadeAtivo,
                    onAlterarFadeAtivo = { ativo ->
                        fadeAtivo = ativo
                        salvarFadeAtivo(context, ativo)
                    },
                    fadeSegundos = fadeSegundos,
                    onAlterarFadeSegundos = { segundos ->
                        fadeSegundos = segundos
                        salvarFadeSegundos(context, segundos)
                    },
                    pastaFixa = pastaFixa,
                    onAlterarPastaFixa = { fixa ->
                        pastaFixa = fixa
                        salvarPastaFixa(context, fixa)
                        if (fixa) {
                            salvarPastaPreferida(context, pastaSelecionada)
                        }
                    },
                    pastaSelecionada = pastaSelecionada,
                    pastasDisponiveis = pastasDisponiveis,
                    onSelecionarPasta = { novaPasta ->
                        selecionarPasta(novaPasta)
                    },
                    onAtualizarPastas = { atualizarPastas() },
                    subTelaAtual = subTelaConfig,
                    onAlterarSubTela = { subTelaConfig = it }
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            if (musicaAtual != null) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth()
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { telaCheiaAberta = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiniaturaCapaFaixa(musica = musicaAtual, selecionada = false)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = musicaAtual.titulo,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = musicaAtual.artista,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = { alternarPlayPause() }) {
                        Icon(
                            imageVector = if (estaTocando) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (estaTocando) "Pausar" else "Tocar"
                        )
                    }
                    IconButton(onClick = { ControladorReproducao.proximaMusica() }) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Próxima música")
                    }
                }
            }

            BarraInferior(
                abaSelecionada = abaSelecionada,
                onSelecionarAba = { novaAba ->
                    if (novaAba == 1 && abaSelecionada == 1) subTelaConfig = null
                    abaSelecionada = novaAba
                },
                onAbrirPlayer = { if (musicaAtual != null) telaCheiaAberta = true }
            )
        }

        AnimatedVisibility(
            visible = telaCheiaAberta && musicaAtual != null,
            enter = fadeIn(
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            ) + slideInVertically(
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                initialOffsetY = { alturaTotal -> alturaTotal / 10 }
            ),
            exit = fadeOut(
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
            ) + slideOutVertically(
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                targetOffsetY = { alturaTotal -> alturaTotal / 10 }
            )
        ) {
            val faixaExibida = musicaAtual ?: return@AnimatedVisibility
            TelaCheiaPlayer(
                musica = faixaExibida,
                favorita = faixaExibida.id in favoritas,
                onFavoritar = { alternarFavorita(faixaExibida.id) },
                timerRestanteMs = estadoReproducao.timerRestanteMs,
                onDefinirTimer = { ControladorReproducao.definirTimer(it) },
                capa = capaAlbum,
                corDestaque = corDestaqueCapa,
                temaAtual = temaAtual,
                estaTocando = estaTocando,
                repetirFaixa = repetirFaixa,
                ordemAleatoria = ordemAleatoria,
                velocidade = velocidadeAtual,
                progresso = progresso,
                posicaoAtualMs = posicaoAtualMs,
                duracaoTotalMs = duracaoTotalMs,
                podeAnterior = estadoReproducao.musicasDaPasta.isNotEmpty(),
                podeProxima = estadoReproducao.musicasDaPasta.isNotEmpty(),
                onFechar = { telaCheiaAberta = false },
                onPlayPause = { alternarPlayPause() },
                onRepetir = { ControladorReproducao.alternarRepetir() },
                onAlternarAleatorio = { ControladorReproducao.alternarAleatorio() },
                onVoltar10s = { ControladorReproducao.pularSegundos(-10_000) },
                onAvancar10s = { ControladorReproducao.pularSegundos(10_000) },
                onAnterior = { ControladorReproducao.musicaAnterior() },
                onProxima = { ControladorReproducao.proximaMusica(automatico = false) },
                onSelecionarVelocidade = { novoIndice ->
                    ControladorReproducao.selecionarVelocidade(novoIndice)
                },
                onArrastarProgresso = { novoValor ->
                    ControladorReproducao.definirArrastando(
                        arrastando = true,
                        progressoPreview = novoValor
                    )
                },
                onSoltarProgresso = {
                    ControladorReproducao.confirmarArrastoProgresso()
                }
            )
        }

        // Por cima de tudo: o app já carrega por baixo enquanto o vídeo toca.
        if (mostrarBoot) {
            TelaBoot(onTerminar = { mostrarBoot = false })
        }
    }
}

@Composable
private fun IconeControleToggle(
    icone: ImageVector,
    ativo: Boolean,
    corAtivo: Color,
    corInativo: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .semantics {
                stateDescription = if (ativo) "Ativado" else "Desativado"
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icone,
            contentDescription = contentDescription,
            tint = if (ativo) corAtivo else corInativo,
            modifier = Modifier.size(22.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(if (ativo) corAtivo else Color.Transparent)
        )
    }
}

private object CacheCapasLista {
    private val cache = LruCache<Long, ImageBitmap>(120)
    private val semCapa = mutableSetOf<Long>()

    fun obter(id: Long): ImageBitmap? = cache.get(id)

    fun naoTemCapa(id: Long): Boolean = synchronized(semCapa) { id in semCapa }

    fun salvar(id: Long, imagem: ImageBitmap?) {
        if (imagem != null) {
            cache.put(id, imagem)
            synchronized(semCapa) { semCapa.remove(id) }
        } else {
            synchronized(semCapa) { semCapa.add(id) }
        }
    }
}

@Composable
fun MiniaturaCapaFaixa(
    musica: MusicaLocal,
    selecionada: Boolean
) {
    val context = LocalContext.current
    var miniatura by remember(musica.id) { mutableStateOf(CacheCapasLista.obter(musica.id)) }

    LaunchedEffect(musica.id) {
        if (miniatura == null && !CacheCapasLista.naoTemCapa(musica.id)) {
            val carregada = carregarMiniaturaCapa(context, musica.uri)
            CacheCapasLista.salvar(musica.id, carregada)
            miniatura = carregada
        }
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selecionada) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val img = miniatura
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = "Capa de ${musica.titulo}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = if (selecionada) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

suspend fun carregarMiniaturaCapa(
    context: Context,
    uri: Uri,
    tamanhoAlvoPx: Int = 128
): ImageBitmap? {
    return withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val bitmap = try {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture
            if (bytes != null) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while ((bounds.outWidth / sample) > tamanhoAlvoPx * 2 &&
                    (bounds.outHeight / sample) > tamanhoAlvoPx * 2
                ) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    context.contentResolver.loadThumbnail(
                        uri,
                        Size(tamanhoAlvoPx, tamanhoAlvoPx),
                        null
                    )
                }.getOrNull()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
        bitmap?.asImageBitmap()
    }
}

private fun Color.escurecerParaFundo(fator: Float): Color {
    return Color(
        red = (red * fator).coerceIn(0f, 1f),
        green = (green * fator).coerceIn(0f, 1f),
        blue = (blue * fator).coerceIn(0f, 1f),
        alpha = 1f
    )
}

suspend fun extrairCorDestaque(bitmap: Bitmap): Color {
    return withContext(Dispatchers.Default) {
        val largura = bitmap.width.coerceAtLeast(1)
        val altura = bitmap.height.coerceAtLeast(1)
        val passoX = (largura / 16).coerceAtLeast(1)
        val passoY = (altura / 16).coerceAtLeast(1)

        var somaR = 0L
        var somaG = 0L
        var somaB = 0L
        var contagem = 0L

        for (y in 0 until altura step passoY) {
            for (x in 0 until largura step passoX) {
                val pixel = bitmap[x, y]
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)
                val maxCanal = maxOf(r, g, b)
                val minCanal = minOf(r, g, b)
                if (maxCanal > 40 && (maxCanal - minCanal) > 20) {
                    somaR += r
                    somaG += g
                    somaB += b
                    contagem++
                }
            }
        }

        if (contagem == 0L) {
            Color(0xFF6750A4)
        } else {
            Color(
                red = (somaR / contagem).toInt().coerceIn(0, 255),
                green = (somaG / contagem).toInt().coerceIn(0, 255),
                blue = (somaB / contagem).toInt().coerceIn(0, 255)
            )
        }
    }
}

suspend fun carregarCapaAlbum(context: Context, uri: Uri): Bitmap? {
    return withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture
            if (bytes != null) {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}

// Consulta o MediaStore fora da thread principal para a tela não travar
// em bibliotecas grandes. Se a permissão tiver sido revogada, devolve
// lista vazia em vez de derrubar o app.
suspend fun buscarTodasMusicas(context: Context): List<MusicaLocal> =
    withContext(Dispatchers.IO) {
        try {
            buscarTodasMusicasInterno(context)
        } catch (_: SecurityException) {
            emptyList()
        }
    }

private fun buscarTodasMusicasInterno(context: Context): List<MusicaLocal> {
    val lista = mutableListOf<MusicaLocal>()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    val projection = mutableListOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.ALBUM
    ).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.Audio.Media.RELATIVE_PATH)
        }
    }.toTypedArray()

    context.contentResolver.query(
        collection,
        projection,
        null,
        null,
        "${MediaStore.Audio.Media.TITLE} ASC"
    )?.use { cursor ->
        val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
        } else {
            -1
        }

        while (cursor.moveToNext()) {
            val id = cursor.getLong(idCol)
            val titulo = cursor.getString(titleCol) ?: "Sem título"
            val artista = cursor.getString(artistCol) ?: "Artista desconhecido"
            val duracao = cursor.getInt(durationCol)
            val pasta = if (pathCol >= 0) {
                cursor.getString(pathCol) ?: "Sem pasta"
            } else {
                "Armazenamento"
            }
            val uri = ContentUris.withAppendedId(collection, id)

            lista.add(
                MusicaLocal(
                    id = id,
                    titulo = titulo,
                    artista = artista,
                    duracaoMs = duracao,
                    pastaRelativa = pasta,
                    uri = uri,
                    album = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM))
                        ?: "Álbum desconhecido"
                )
            )
        }
    }

    return lista
}

// Remove acentos e baixa a caixa, para "musica" encontrar "Música".
fun normalizarTexto(texto: String): String {
    val semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    return semAcentos.lowercase(Locale.ROOT)
}

fun formatarTempo(ms: Int): String {
    val totalSegundos = (ms / 1000).coerceAtLeast(0)
    val minutos = totalSegundos / 60
    val segundos = totalSegundos % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutos, segundos)
}