package com.luspicy.music

import android.content.Context
import androidx.core.content.edit

private const val PREFS_RECURSOS = "luspicy_recursos"

private fun prefs(context: Context) =
    context.getSharedPreferences(PREFS_RECURSOS, Context.MODE_PRIVATE)

enum class Ordenacao(val rotulo: String) {
    TITULO("Título"),
    ARTISTA("Artista"),
    DURACAO("Duração");

    fun aplicar(lista: List<MusicaLocal>): List<MusicaLocal> = when (this) {
        TITULO -> lista.sortedBy { normalizarTexto(it.titulo) }
        ARTISTA -> lista.sortedWith(
            compareBy({ normalizarTexto(it.artista) }, { normalizarTexto(it.titulo) })
        )
        DURACAO -> lista.sortedBy { it.duracaoMs }
    }
}

fun lerOrdenacao(context: Context): Ordenacao =
    Ordenacao.entries.firstOrNull { it.name == prefs(context).getString("ordenacao", null) }
        ?: Ordenacao.TITULO

fun salvarOrdenacao(context: Context, ordenacao: Ordenacao) {
    prefs(context).edit { putString("ordenacao", ordenacao.name) }
}

fun lerFavoritas(context: Context): Set<Long> =
    prefs(context).getStringSet("favoritas", emptySet())
        .orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

fun salvarFavoritas(context: Context, ids: Set<Long>) {
    prefs(context).edit { putStringSet("favoritas", ids.map { it.toString() }.toSet()) }
}

/** Última faixa ouvida e o ponto onde parou (id, posição em ms). */
fun lerUltimaReproducao(context: Context): Pair<Long, Int>? {
    val id = prefs(context).getLong("ultima_id", -1L)
    return if (id < 0) null else id to prefs(context).getInt("ultima_posicao", 0)
}

fun salvarUltimaReproducao(context: Context, id: Long, posicaoMs: Int) {
    prefs(context).edit {
        putLong("ultima_id", id)
        putInt("ultima_posicao", posicaoMs)
    }
}
