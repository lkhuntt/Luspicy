package com.luspicy.music

import android.os.SystemClock
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.os.PowerManager
import androidx.compose.ui.graphics.Color
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

val VELOCIDADES_DISPONIVEIS = listOf(1.0f, 1.25f, 1.5f)

data class EstadoReproducao(
    val pastaAtual: String = "",
    val musicasDaPasta: List<MusicaLocal> = emptyList(),
    val indiceAtual: Int = -1,
    val estaTocando: Boolean = false,
    val repetirFaixa: Boolean = false,
    val ordemAleatoria: Boolean = false,
    val indiceVelocidade: Int = 0,
    val progresso: Float = 0f,
    val posicaoAtualMs: Int = 0,
    val duracaoTotalMs: Int = 1,
    val capaAlbum: Bitmap? = null,
    val corDestaqueCapa: Color? = null,
    val fadeAtivo: Boolean = false,
    val fadeSegundos: Int = 5,
    val timerRestanteMs: Long = 0L
) {
    val musicaAtual: MusicaLocal?
        get() = musicasDaPasta.getOrNull(indiceAtual)

    val velocidadeAtual: Float
        get() = VELOCIDADES_DISPONIVEIS.getOrElse(indiceVelocidade) { 1.0f }
}

object ControladorReproducao {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _estado = MutableStateFlow(EstadoReproducao())
    val estado: StateFlow<EstadoReproducao> = _estado.asStateFlow()

    private val _eventosSessao = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val eventosSessao = _eventosSessao.asSharedFlow()

    private var appContext: Context? = null
    private var inicializado = false

    private var mediaPlayer: MediaPlayer? = null
    private var playerPreparado = false
    private var playerSainte: MediaPlayer? = null
    private var playerQueJaIniciouFade: MediaPlayer? = null
    private var fadeOutJob: Job? = null
    private var fadeInJob: Job? = null
    private var progressoJob: Job? = null
    private var capaJob: Job? = null
    private var estaArrastando = false
    private val historicoAleatorio = mutableListOf<Int>()
    private var timerJob: Job? = null
    // Faixa restaurada da sessão anterior (id, posição), aplicada no primeiro play.
    private var retomada: Pair<Long, Int>? = null

    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var pausadoPorPerdaTemporariaFoco = false
    private var volumeReduzidoPorFoco = false
    // Pausa pedida enquanto a faixa ainda está preparando: vale assim que
    // o preparo termina, em vez de a música começar tocando mesmo assim.
    private var pausaSolicitadaDurantePreparo = false
    private var callbackDispositivosRegistrado = false

    // Ao desconectar o fone (com fio, Bluetooth ou USB), pausa na hora para
    // a música não continuar no alto-falante. Reconectar NÃO retoma sozinho:
    // quem dá play de novo é a pessoa. Isso complementa o receiver de
    // ACTION_AUDIO_BECOMING_NOISY que fica no serviço.
    private val callbackDispositivosAudio = object : AudioDeviceCallback() {
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            val saiuFone = removedDevices.any { dispositivo ->
                dispositivo.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    dispositivo.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    dispositivo.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    dispositivo.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        dispositivo.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        dispositivo.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                        dispositivo.type == AudioDeviceInfo.TYPE_HEARING_AID)
            }
            if (saiuFone && _estado.value.estaTocando) {
                pausar()
            }
        }
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pausadoPorPerdaTemporariaFoco = false
                pausar()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_estado.value.estaTocando) {
                    pausadoPorPerdaTemporariaFoco = true
                    pausar(manterFoco = true)
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (playerPreparado) {
                    volumeReduzidoPorFoco = true
                    runCatching { mediaPlayer?.setVolume(0.25f, 0.25f) }
                }
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                if (playerPreparado && volumeReduzidoPorFoco) {
                    volumeReduzidoPorFoco = false
                    runCatching { mediaPlayer?.setVolume(1f, 1f) }
                }
                if (pausadoPorPerdaTemporariaFoco) {
                    pausadoPorPerdaTemporariaFoco = false
                    retomar()
                }
            }
        }
    }

    fun inicializar(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        if (audioManager == null) {
            audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }
        if (!callbackDispositivosRegistrado) {
            callbackDispositivosRegistrado = true
            runCatching {
                audioManager?.registerAudioDeviceCallback(
                    callbackDispositivosAudio,
                    Handler(Looper.getMainLooper())
                )
            }
        }
        if (!inicializado) {
            inicializado = true
            _estado.update {
                it.copy(
                    fadeAtivo = lerFadeAtivo(appCtx),
                    fadeSegundos = lerFadeSegundos(appCtx)
                )
            }
        }
    }

    fun atualizarConfigFade(ativo: Boolean, segundos: Int) {
        _estado.update {
            it.copy(
                fadeAtivo = ativo,
                fadeSegundos = segundos.coerceIn(1, 12)
            )
        }
    }

    /** Pausa a música depois de [minutos]; 0 cancela o timer. */
    fun definirTimer(minutos: Int) {
        timerJob?.cancel()
        if (minutos <= 0) {
            _estado.update { it.copy(timerRestanteMs = 0L) }
            return
        }
        val fim = SystemClock.elapsedRealtime() + minutos * 60_000L
        timerJob = scope.launch {
            var restante = fim - SystemClock.elapsedRealtime()
            while (restante > 0) {
                _estado.update { it.copy(timerRestanteMs = restante) }
                delay(1000.milliseconds)
                restante = fim - SystemClock.elapsedRealtime()
            }
            _estado.update { it.copy(timerRestanteMs = 0L) }
            pausadoPorPerdaTemporariaFoco = false
            pausar()
        }
    }

    private fun salvarPontoAtual() {
        val ctx = appContext ?: return
        val faixa = _estado.value.musicaAtual ?: return
        salvarUltimaReproducao(ctx, faixa.id, _estado.value.posicaoAtualMs)
    }

    private fun restaurarUltimaFaixa() {
        val ctx = appContext ?: return
        if (mediaPlayer != null || _estado.value.musicaAtual != null) return
        val salvo = lerUltimaReproducao(ctx) ?: return
        val indice = _estado.value.musicasDaPasta.indexOfFirst { it.id == salvo.first }
        if (indice < 0) return
        val faixa = _estado.value.musicasDaPasta[indice]
        val total = faixa.duracaoMs.coerceAtLeast(1)
        val posicao = salvo.second.coerceIn(0, total)
        retomada = faixa.id to posicao
        _estado.update {
            it.copy(
                indiceAtual = indice,
                posicaoAtualMs = posicao,
                duracaoTotalMs = total,
                progresso = posicao.toFloat() / total
            )
        }
        carregarCapaDaFaixa(faixa)
    }

    fun atualizarListaDaPasta(pasta: String, musicas: List<MusicaLocal>) {
        val atual = _estado.value
        if (atual.musicasDaPasta.map { it.id } != musicas.map { it.id }) {
            historicoAleatorio.clear()
        }
        val faixaAtualId = atual.musicaAtual?.id

        if (atual.pastaAtual == pasta && faixaAtualId != null) {
            val novoIndice = musicas.indexOfFirst { it.id == faixaAtualId }
            if (novoIndice >= 0) {
                _estado.update {
                    it.copy(
                        pastaAtual = pasta,
                        musicasDaPasta = musicas,
                        indiceAtual = novoIndice
                    )
                }
                return
            }
        }

        if (atual.musicaAtual == null) {
            _estado.update {
                it.copy(
                    pastaAtual = pasta,
                    musicasDaPasta = musicas,
                    indiceAtual = -1
                )
            }
            restaurarUltimaFaixa()
        }
    }

    fun trocarPasta(
        novaPasta: String,
        novasMusicas: List<MusicaLocal>,
        forcar: Boolean = false
    ) {
        if (!forcar && _estado.value.pastaAtual == novaPasta) return
        pausaSolicitadaDurantePreparo = false
        volumeReduzidoPorFoco = false
        limparFadeEmAndamento()
        historicoAleatorio.clear()
        capaJob?.cancel()
        progressoJob?.cancel()
        playerPreparado = false
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        abandonarAudioFocus()
        _estado.update {
            it.copy(
                pastaAtual = novaPasta,
                musicasDaPasta = novasMusicas,
                indiceAtual = -1,
                estaTocando = false,
                progresso = 0f,
                posicaoAtualMs = 0,
                duracaoTotalMs = 1,
                capaAlbum = null,
                corDestaqueCapa = null
            )
        }
        notificarSessao()
    }

    fun tocarMusicaNoIndice(novoIndice: Int) {
        val ctx = appContext ?: return
        val musicas = _estado.value.musicasDaPasta
        val faixa = musicas.getOrNull(novoIndice) ?: return

        solicitarAudioFocus()
        limparFadeEmAndamento()
        pausaSolicitadaDurantePreparo = false
        volumeReduzidoPorFoco = false
        playerPreparado = false
        runCatching { mediaPlayer?.release() }

        val novoPlayer = criarMediaPlayerBase(ctx)
        mediaPlayer = novoPlayer

        _estado.update {
            it.copy(
                indiceAtual = novoIndice,
                estaTocando = true,
                posicaoAtualMs = 0,
                progresso = 0f,
                duracaoTotalMs = faixa.duracaoMs.coerceAtLeast(1)
            )
        }
        val inicioMs = retomada?.takeIf { it.first == faixa.id }?.second ?: 0
        retomada = null
        salvarUltimaReproducao(ctx, faixa.id, inicioMs)
        carregarCapaDaFaixa(faixa)
        // Sobe o serviço em primeiro plano: é ele que mantém a reprodução
        // em segundo plano e mostra a notificação de mídia com controles.
        garantirServicoEmPrimeiroPlano()

        val preparoOk = runCatching {
            novoPlayer.apply {
                setDataSource(ctx, faixa.uri)
                isLooping = _estado.value.repetirFaixa
                setOnCompletionListener { mp ->
                    aoCompletarFaixa(mp)
                }
                setOnErrorListener { mp, _, _ ->
                    if (mediaPlayer === mp) {
                        playerPreparado = false
                        pausaSolicitadaDurantePreparo = false
                        progressoJob?.cancel()
                        _estado.update { it.copy(estaTocando = false) }
                        notificarSessao()
                    }
                    true
                }
                setOnPreparedListener { mp ->
                    if (mediaPlayer !== mp) {
                        runCatching { mp.release() }
                        return@setOnPreparedListener
                    }
                    playerPreparado = true
                    val duracao = mp.duration.coerceAtLeast(1)
                    if (inicioMs in 1 until duracao) {
                        mp.seekTo(inicioMs)
                    }
                    if (pausaSolicitadaDurantePreparo) {
                        pausaSolicitadaDurantePreparo = false
                        _estado.update {
                            it.copy(
                                estaTocando = false,
                                duracaoTotalMs = duracao,
                                posicaoAtualMs = inicioMs,
                                progresso = (inicioMs.toFloat() / duracao).coerceIn(0f, 1f)
                            )
                        }
                        notificarSessao()
                        return@setOnPreparedListener
                    }
                    mp.setVolume(1f, 1f)
                    mp.start()
                    aplicarVelocidade(mp, _estado.value.velocidadeAtual)
                    _estado.update {
                        it.copy(
                            estaTocando = true,
                            duracaoTotalMs = duracao,
                            posicaoAtualMs = inicioMs,
                            progresso = (inicioMs.toFloat() / duracao).coerceIn(0f, 1f)
                        )
                    }
                    iniciarLoopProgresso()
                    notificarSessao()
                }
                prepareAsync()
            }
        }.isSuccess
        if (!preparoOk) {
            playerPreparado = false
            _estado.update { it.copy(estaTocando = false) }
            notificarSessao()
        }
    }

    fun alternarPlayPause() {
        val player = mediaPlayer
        if (player == null) {
            val estadoAtual = _estado.value
            if (estadoAtual.musicasDaPasta.isNotEmpty()) {
                val alvo = if (estadoAtual.indiceAtual in estadoAtual.musicasDaPasta.indices) {
                    estadoAtual.indiceAtual
                } else {
                    0
                }
                tocarMusicaNoIndice(alvo)
            }
            return
        }
        if (!playerPreparado) {
            // Ainda preparando: alterna a intenção de tocar/pausar.
            if (pausaSolicitadaDurantePreparo) retomar() else pausar()
            return
        }

        if (player.isPlaying) {
            pausar()
        } else {
            retomar()
        }
    }

    fun pausar(manterFoco: Boolean = false) {
        val player = mediaPlayer ?: return
        limparFadeEmAndamento()
        volumeReduzidoPorFoco = false
        if (!playerPreparado) {
            pausaSolicitadaDurantePreparo = true
            progressoJob?.cancel()
            if (!manterFoco) {
                pausadoPorPerdaTemporariaFoco = false
                abandonarAudioFocus()
            }
            _estado.update { it.copy(estaTocando = false) }
            notificarSessao()
            return
        }
        if (player.isPlaying) {
            runCatching { player.pause() }
        }
        progressoJob?.cancel()
        if (!manterFoco) {
            pausadoPorPerdaTemporariaFoco = false
            abandonarAudioFocus()
        }
        _estado.update { it.copy(estaTocando = false) }
        salvarPontoAtual()
        notificarSessao()
    }

    fun retomar() {
        val player = mediaPlayer
        if (player == null) {
            val estadoAtual = _estado.value
            if (estadoAtual.musicasDaPasta.isNotEmpty()) {
                val alvo = if (estadoAtual.indiceAtual in estadoAtual.musicasDaPasta.indices) {
                    estadoAtual.indiceAtual
                } else {
                    0
                }
                tocarMusicaNoIndice(alvo)
            }
            return
        }
        if (!playerPreparado) {
            pausaSolicitadaDurantePreparo = false
            solicitarAudioFocus()
            garantirServicoEmPrimeiroPlano()
            _estado.update { it.copy(estaTocando = true) }
            notificarSessao()
            return
        }
        solicitarAudioFocus()
        garantirServicoEmPrimeiroPlano()
        runCatching {
            player.setVolume(1f, 1f)
            player.start()
            aplicarVelocidade(player, _estado.value.velocidadeAtual)
        }
        _estado.update { it.copy(estaTocando = true) }
        iniciarLoopProgresso()
        notificarSessao()
    }

    fun proximaMusica(automatico: Boolean = false) {
        val atual = _estado.value.indiceAtual
        val proximo = obterProximoIndice(atual, automatico)
        if (proximo != null) {
            tocarMusicaNoIndice(proximo)
        }
    }

    fun musicaAnterior() {
        val estadoAtual = _estado.value
        val musicas = estadoAtual.musicasDaPasta
        if (musicas.isEmpty()) return

        val anterior = if (estadoAtual.ordemAleatoria && historicoAleatorio.isNotEmpty()) {
            historicoAleatorio.removeAt(historicoAleatorio.lastIndex)
        } else if (estadoAtual.indiceAtual > 0) {
            estadoAtual.indiceAtual - 1
        } else {
            musicas.lastIndex
        }
        tocarMusicaNoIndice(anterior)
    }

    fun pularSegundos(deltaMs: Int) {
        val player = mediaPlayer ?: return
        if (!playerPreparado) return
        limparFadeEmAndamento()
        val total = player.duration.coerceAtLeast(1)
        val destino = (player.currentPosition + deltaMs).coerceIn(0, total)
        player.seekTo(destino)
        _estado.update {
            it.copy(
                posicaoAtualMs = destino,
                duracaoTotalMs = total,
                progresso = (destino.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            )
        }
        notificarSessao()
    }

    fun definirArrastando(arrastando: Boolean, progressoPreview: Float = _estado.value.progresso) {
        estaArrastando = arrastando
        if (arrastando) {
            val total = _estado.value.duracaoTotalMs.coerceAtLeast(1)
            val previewMs = (progressoPreview * total).toInt()
            _estado.update {
                it.copy(
                    progresso = progressoPreview.coerceIn(0f, 1f),
                    posicaoAtualMs = previewMs
                )
            }
        }
    }

    fun buscarPosicaoMs(destinoMs: Int) {
        val player = mediaPlayer ?: return
        if (!playerPreparado) return
        limparFadeEmAndamento()
        val total = player.duration.coerceAtLeast(1)
        val clamped = destinoMs.coerceIn(0, total)
        player.seekTo(clamped)
        _estado.update {
            it.copy(
                posicaoAtualMs = clamped,
                duracaoTotalMs = total,
                progresso = (clamped.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            )
        }
        notificarSessao()
    }

    fun confirmarArrastoProgresso() {
        val player = mediaPlayer
        if (player != null && playerPreparado) {
            val total = player.duration.coerceAtLeast(1)
            val destino = (_estado.value.progresso * total).toInt().coerceIn(0, total)
            limparFadeEmAndamento()
            player.seekTo(destino)
            _estado.update {
                it.copy(
                    posicaoAtualMs = destino,
                    duracaoTotalMs = total
                )
            }
            notificarSessao()
        }
        estaArrastando = false
    }

    fun alternarRepetir() {
        val novoRepetir = !_estado.value.repetirFaixa
        runCatching { mediaPlayer?.isLooping = novoRepetir }
        _estado.update { it.copy(repetirFaixa = novoRepetir) }
    }

    fun alternarAleatorio() {
        historicoAleatorio.clear()
        _estado.update { it.copy(ordemAleatoria = !it.ordemAleatoria) }
    }

    fun selecionarVelocidade(novoIndice: Int) {
        val idxSeguro = novoIndice.coerceIn(0, VELOCIDADES_DISPONIVEIS.lastIndex)
        val novaVelocidade = VELOCIDADES_DISPONIVEIS[idxSeguro]
        _estado.update { it.copy(indiceVelocidade = idxSeguro) }
        val player = mediaPlayer
        if (player != null && playerPreparado) {
            aplicarVelocidade(player, novaVelocidade)
            notificarSessao()
        }
    }

    fun pararCompletamente() {
        salvarPontoAtual()
        definirTimer(0)
        retomada = null
        limparFadeEmAndamento()
        progressoJob?.cancel()
        progressoJob = null
        playerPreparado = false
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        pausadoPorPerdaTemporariaFoco = false
        pausaSolicitadaDurantePreparo = false
        volumeReduzidoPorFoco = false
        abandonarAudioFocus()
        _estado.update {
            it.copy(
                estaTocando = false,
                posicaoAtualMs = 0,
                progresso = 0f
            )
        }
        notificarSessao()
    }

    private fun criarMediaPlayerBase(ctx: Context): MediaPlayer {
        return MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)
        }
    }

    private fun aplicarVelocidade(player: MediaPlayer, velocidade: Float) {
        val foiTocando = player.isPlaying
        runCatching {
            player.playbackParams = PlaybackParams().apply {
                speed = velocidade
            }
            if (!foiTocando) {
                player.pause()
            }
        }
    }

    private fun aoCompletarFaixa(mp: MediaPlayer) {
        if (mediaPlayer !== mp || _estado.value.repetirFaixa) return
        val proximo = obterProximoIndice(_estado.value.indiceAtual, automatico = true)
        if (proximo != null) {
            tocarMusicaNoIndice(proximo)
        } else {
            progressoJob?.cancel()
            abandonarAudioFocus()
            runCatching { mp.seekTo(0) }
            _estado.update {
                it.copy(
                    estaTocando = false,
                    posicaoAtualMs = 0,
                    progresso = 0f
                )
            }
            notificarSessao()
        }
    }

    private fun obterProximoIndice(atual: Int, automatico: Boolean): Int? {
        val estadoAtual = _estado.value
        val musicas = estadoAtual.musicasDaPasta
        if (musicas.isEmpty()) return null
        if (musicas.size == 1) return if (automatico) null else 0

        return if (estadoAtual.ordemAleatoria) {
            val candidatos = musicas.indices.filter { it != atual && it !in historicoAleatorio }
            val pool = candidatos.ifEmpty {
                historicoAleatorio.clear()
                musicas.indices.filter { it != atual }
            }
            if (atual in musicas.indices) {
                historicoAleatorio.add(atual)
            }
            pool.random()
        } else {
            if (atual + 1 < musicas.size) {
                atual + 1
            } else if (automatico) {
                null
            } else {
                0
            }
        }
    }

    private fun iniciarLoopProgresso() {
        progressoJob?.cancel()
        progressoJob = scope.launch {
            var ciclos = 0
            while (isActive && _estado.value.estaTocando) {
                val player = mediaPlayer
                val estadoAtual = _estado.value
                if (player != null && playerPreparado && !estaArrastando) {
                    val atual = runCatching { player.currentPosition.coerceAtLeast(0) }.getOrDefault(0)
                    val total = runCatching { player.duration.coerceAtLeast(1) }.getOrDefault(1)
                    _estado.update {
                        it.copy(
                            posicaoAtualMs = atual,
                            duracaoTotalMs = total,
                            progresso = (atual.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        )
                    }

                    val temProximo = if (estadoAtual.ordemAleatoria) {
                        estadoAtual.musicasDaPasta.size > 1
                    } else {
                        estadoAtual.indiceAtual + 1 < estadoAtual.musicasDaPasta.size
                    }

                    if (
                        estadoAtual.fadeAtivo &&
                        !estadoAtual.repetirFaixa &&
                        temProximo &&
                        player !== playerQueJaIniciouFade &&
                        estadoAtual.indiceAtual in estadoAtual.musicasDaPasta.indices &&
                        total > 1500
                    ) {
                        val fadeAlvoMs = (estadoAtual.fadeSegundos * 1000).coerceAtMost(total / 2)
                        val restanteMs = total - atual
                        if (restanteMs in 1..fadeAlvoMs) {
                            val proximo = obterProximoIndice(estadoAtual.indiceAtual, automatico = true)
                            if (proximo != null) {
                                iniciarCrossfadeParaProximo(
                                    proximoIndice = proximo,
                                    duracaoFadeRealMs = (restanteMs / estadoAtual.velocidadeAtual).toInt()
                                )
                            }
                        }
                    }
                }
                if (++ciclos % 25 == 0) salvarPontoAtual()
                delay(200.milliseconds)
            }
        }
    }

    private fun iniciarCrossfadeParaProximo(proximoIndice: Int, duracaoFadeRealMs: Int) {
        val ctx = appContext ?: return
        val outgoing = mediaPlayer ?: return
        val faixa = _estado.value.musicasDaPasta.getOrNull(proximoIndice) ?: return

        fadeOutJob?.cancel()
        fadeInJob?.cancel()
        runCatching { playerSainte?.stop() }
        runCatching { playerSainte?.release() }

        playerQueJaIniciouFade = outgoing
        outgoing.setOnCompletionListener(null)
        playerSainte = outgoing

        val duracaoMs = duracaoFadeRealMs.coerceIn(300, 12_000)
        fadeOutJob = scope.launch {
            val passos = 24
            val intervaloMs = (duracaoMs / passos).coerceAtLeast(16)
            for (i in 1..passos) {
                if (!isActive) return@launch
                val vol = (1f - (i.toFloat() / passos.toFloat())).coerceIn(0f, 1f)
                runCatching { outgoing.setVolume(vol, vol) }
                delay(intervaloMs.milliseconds)
            }
            runCatching { outgoing.stop() }
            runCatching { outgoing.release() }
            if (playerSainte === outgoing) {
                playerSainte = null
            }
        }

        playerPreparado = false
        val incoming = criarMediaPlayerBase(ctx)
        mediaPlayer = incoming

        _estado.update {
            it.copy(
                indiceAtual = proximoIndice,
                posicaoAtualMs = 0,
                progresso = 0f,
                duracaoTotalMs = faixa.duracaoMs.coerceAtLeast(1)
            )
        }
        carregarCapaDaFaixa(faixa)

        val preparoOk = runCatching {
            incoming.apply {
                setDataSource(ctx, faixa.uri)
                isLooping = _estado.value.repetirFaixa
                setOnCompletionListener { mp ->
                    aoCompletarFaixa(mp)
                }
                setOnPreparedListener { mp ->
                    if (mediaPlayer !== mp) {
                        runCatching { mp.release() }
                        return@setOnPreparedListener
                    }
                    playerPreparado = true
                    val duracao = mp.duration.coerceAtLeast(1)
                    if (pausaSolicitadaDurantePreparo) {
                        pausaSolicitadaDurantePreparo = false
                        mp.setVolume(1f, 1f)
                        _estado.update {
                            it.copy(
                                estaTocando = false,
                                duracaoTotalMs = duracao,
                                posicaoAtualMs = 0,
                                progresso = 0f
                            )
                        }
                        notificarSessao()
                        return@setOnPreparedListener
                    }
                    mp.setVolume(0f, 0f)
                    mp.start()
                    aplicarVelocidade(mp, _estado.value.velocidadeAtual)
                    _estado.update {
                        it.copy(
                            estaTocando = true,
                            duracaoTotalMs = duracao,
                            posicaoAtualMs = 0,
                            progresso = 0f
                        )
                    }
                    notificarSessao()

                    fadeInJob?.cancel()
                    fadeInJob = scope.launch {
                        val passos = 24
                        val intervaloMs = (duracaoMs / passos).coerceAtLeast(16)
                        for (i in 1..passos) {
                            if (!isActive || mediaPlayer !== mp) return@launch
                            val vol = (i.toFloat() / passos.toFloat()).coerceIn(0f, 1f)
                            runCatching { mp.setVolume(vol, vol) }
                            delay(intervaloMs.milliseconds)
                        }
                        if (mediaPlayer === mp) {
                            runCatching { mp.setVolume(1f, 1f) }
                        }
                    }
                }
                prepareAsync()
            }
        }.isSuccess
        if (!preparoOk) {
            limparFadeEmAndamento()
            _estado.update { it.copy(estaTocando = false) }
            notificarSessao()
        }
    }

    private fun limparFadeEmAndamento() {
        fadeOutJob?.cancel()
        fadeOutJob = null
        fadeInJob?.cancel()
        fadeInJob = null
        runCatching { playerSainte?.stop() }
        runCatching { playerSainte?.release() }
        playerSainte = null
        if (playerPreparado) {
            runCatching { mediaPlayer?.setVolume(1f, 1f) }
        }
    }

    private fun carregarCapaDaFaixa(faixa: MusicaLocal) {
        val ctx = appContext ?: return
        capaJob?.cancel()
        capaJob = scope.launch {
            val bitmap = carregarCapaAlbum(ctx, faixa.uri)
            val cor = bitmap?.let { extrairCorDestaque(it) }
            if (_estado.value.musicaAtual?.id == faixa.id) {
                _estado.update {
                    it.copy(
                        capaAlbum = bitmap,
                        corDestaqueCapa = cor
                    )
                }
                notificarSessao()
            }
        }
    }

    private fun solicitarAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
                .also { audioFocusRequest = it }
            manager.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
    }

    private fun abandonarAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.abandonAudioFocus(focusChangeListener)
        }
    }

    private fun garantirServicoEmPrimeiroPlano() {
        val ctx = appContext ?: return
        val intent = Intent(ctx, MusicPlaybackService::class.java)
        // Em alguns cenários (ex.: play pelo fone com o app em segundo plano
        // e serviço parado) o Android pode barrar o início do serviço em
        // primeiro plano; nesse caso a música toca e a notificação volta
        // quando o serviço conseguir subir, sem derrubar o app.
        runCatching { ContextCompat.startForegroundService(ctx, intent) }
    }

    private fun notificarSessao() {
        _eventosSessao.tryEmit(Unit)
    }
}

class MusicPlaybackService : Service() {

    companion object {
        private const val CANAL_ID = "luspicy_reproducao"
        private const val NOTIFICACAO_ID = 1001

        const val ACTION_TOGGLE_PLAY = "com.luspicy.music.action.TOGGLE_PLAY"
        const val ACTION_NEXT = "com.luspicy.music.action.NEXT"
        const val ACTION_PREVIOUS = "com.luspicy.music.action.PREVIOUS"
        const val ACTION_STOP = "com.luspicy.music.action.STOP"
        const val EXTRA_ABRIR_PLAYER = "abrir_player"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSession
    private lateinit var notificationManager: NotificationManager

    // Fone desconectado (fio ou Bluetooth) com música tocando: o Android
    // avisa aqui e pausamos, para não continuar no alto-falante. Este
    // receiver só existe enquanto o serviço está de pé, ou seja, enquanto
    // há reprodução em segundo plano com notificação.
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                ControladorReproducao.pausar()
            }
        }
    }
    private var noisyRegistrado = false

    override fun onCreate() {
        super.onCreate()
        ControladorReproducao.inicializar(applicationContext)
        notificationManager = getSystemService(NotificationManager::class.java)
        criarCanalNotificacao()

        mediaSession = MediaSession(this, "LuspicyMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    ControladorReproducao.retomar()
                }

                override fun onPause() {
                    ControladorReproducao.pausar()
                }

                override fun onSkipToNext() {
                    ControladorReproducao.proximaMusica(automatico = false)
                }

                override fun onSkipToPrevious() {
                    ControladorReproducao.musicaAnterior()
                }

                override fun onSeekTo(pos: Long) {
                    ControladorReproducao.buscarPosicaoMs(pos.toInt())
                }

                override fun onStop() {
                    ControladorReproducao.pararCompletamente()
                    encerrarServico()
                }
            })
            isActive = true
        }

        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        noisyRegistrado = true

        serviceScope.launch {
            ControladorReproducao.eventosSessao.collect {
                atualizarSessaoENotificacao()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val acao = intent?.action
        if (acao == ACTION_STOP) {
            // Quem chamou pode ter usado startForegroundService: cumpre a
            // obrigação de exibir a notificação antes de encerrar.
            exibirEmForeground(construirNotificacao(ControladorReproducao.estado.value))
            ControladorReproducao.pararCompletamente()
            encerrarServico()
            return START_NOT_STICKY
        }

        exibirEmForeground(construirNotificacao(ControladorReproducao.estado.value))

        when (acao) {
            ACTION_TOGGLE_PLAY -> ControladorReproducao.alternarPlayPause()
            ACTION_NEXT -> ControladorReproducao.proximaMusica(automatico = false)
            ACTION_PREVIOUS -> ControladorReproducao.musicaAnterior()
        }

        atualizarSessaoENotificacao()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!ControladorReproducao.estado.value.estaTocando) {
            encerrarServico()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        if (noisyRegistrado) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyRegistrado = false
        }
        mediaSession.isActive = false
        mediaSession.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun criarCanalNotificacao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL_ID,
                "Reprodução de música",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controles de reprodução em segundo plano"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(canal)
        }
    }

    private fun atualizarSessaoENotificacao() {
        val estado = ControladorReproducao.estado.value
        val musica = estado.musicaAtual

        if (musica != null) {
            val metadata = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, musica.titulo)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, musica.artista)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, estado.duracaoTotalMs.toLong())
                .apply {
                    if (estado.capaAlbum != null) {
                        putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, estado.capaAlbum)
                    }
                }
                .build()
            mediaSession.setMetadata(metadata)
        }

        val stateCode = when {
            estado.estaTocando -> PlaybackState.STATE_PLAYING
            musica != null -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_STOPPED
        }

        val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SEEK_TO or
                PlaybackState.ACTION_STOP

        val playbackState = PlaybackState.Builder()
            .setActions(actions)
            .setState(
                stateCode,
                estado.posicaoAtualMs.toLong(),
                if (estado.estaTocando) estado.velocidadeAtual else 0f
            )
            .build()
        mediaSession.setPlaybackState(playbackState)

        val notificacao = construirNotificacao(estado)
        if (estado.estaTocando) {
            exibirEmForeground(notificacao)
        } else if (musica != null) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            notificationManager.notify(NOTIFICACAO_ID, notificacao)
        } else {
            encerrarServico()
        }
    }

    private fun exibirEmForeground(notificacao: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICACAO_ID,
                notificacao,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICACAO_ID, notificacao)
        }
    }

    private fun encerrarServico() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun construirNotificacao(estado: EstadoReproducao): Notification {
        val musica = estado.musicaAtual
        val abrirAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ABRIR_PLAYER, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            abrirAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val acaoAnterior = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_previous),
            "Anterior",
            criarServicePendingIntent(ACTION_PREVIOUS, 1)
        ).build()

        val acaoPlayPause = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (estado.estaTocando) {
                    android.R.drawable.ic_media_pause
                } else {
                    android.R.drawable.ic_media_play
                }
            ),
            if (estado.estaTocando) "Pausar" else "Tocar",
            criarServicePendingIntent(ACTION_TOGGLE_PLAY, 2)
        ).build()

        val acaoProxima = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_next),
            "Próxima",
            criarServicePendingIntent(ACTION_NEXT, 3)
        ).build()

        val deleteIntent = criarServicePendingIntent(ACTION_STOP, 4)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CANAL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder
            .setSmallIcon(R.drawable.ic_music_notification)
            .setContentTitle(musica?.titulo ?: "Luspicy")
            .setContentText(musica?.artista ?: "Reproduzindo áudio")
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(deleteIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setOngoing(estado.estaTocando)
            .addAction(acaoAnterior)
            .addAction(acaoPlayPause)
            .addAction(acaoProxima)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )


        if (estado.capaAlbum != null) {
            builder.setLargeIcon(estado.capaAlbum)
        }

        return builder.build()
    }

    private fun criarServicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MusicPlaybackService::class.java).apply {
            this.action = action
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getService(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
