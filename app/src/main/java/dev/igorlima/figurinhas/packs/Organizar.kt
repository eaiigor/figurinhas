package dev.igorlima.figurinhas.packs

import java.text.Normalizer
import java.util.Locale

/** Como a tela inicial ordena as pastas. [MEU_JEITO] é a ordem guardada em `packs.json`. */
enum class Ordem(val rotulo: String) {
    MEU_JEITO("Do meu jeito"),
    RECENTES("Mais recentes primeiro"),
    ANTIGAS("Mais antigas primeiro"),
    NOME("Pelo nome, de A a Z"),
}

/** Um item da tela inicial: uma pasta sozinha ou um grupo com as pastas dele. */
sealed class Entrada {
    abstract val nome: String
    data class Solta(val pack: Pack) : Entrada() { override val nome get() = pack.name }
    data class Grupo(override val nome: String, val packs: List<Pack>) : Entrada()
}

/** Nomes dos grupos que já existem, em ordem alfabética (sem ligar pra acento). */
fun gruposExistentes(packs: List<Pack>): List<String> = packs.mapNotNull { it.group }.distinct().sortedBy { simples(it) }

/** Momento em que a pasta foi criada, tirado do id (`p<milissegundos>`). A primeira pasta ("minhas") é a mais antiga. */
fun criadaEm(p: Pack): Long = p.id.removePrefix("p").toLongOrNull() ?: 0L

/** Sem acento e em minúsculas: "Ágape" e "agape" são a mesma coisa pra busca e pra ordem. */
fun simples(texto: String): String =
    Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale("pt", "BR")).trim()

private fun ordenar(packs: List<Pack>, ordem: Ordem): List<Pack> = when (ordem) {
    Ordem.MEU_JEITO -> packs
    Ordem.RECENTES -> packs.sortedByDescending(::criadaEm)
    Ordem.ANTIGAS -> packs.sortedBy(::criadaEm)
    Ordem.NOME -> packs.sortedBy { simples(it.name) }
}

/**
 * Itens da tela inicial: pastas do mesmo grupo viram um item só (grupo de uma pasta só aparece como pasta).
 * [busca] acha pelo nome da pasta ou do grupo, sem ligar pra acento.
 */
fun entradas(packs: List<Pack>, ordem: Ordem, busca: String = ""): List<Entrada> {
    val membros = packs.filter { it.group != null }.groupBy { it.group!! }.filterValues { it.size > 1 }
    val vistos = HashSet<String>()
    val todas = ordenar(packs, ordem).mapNotNull { p ->
        val g = p.group?.takeIf { it in membros }
        when {
            g == null -> Entrada.Solta(p)
            vistos.add(g) -> Entrada.Grupo(g, ordenar(membros.getValue(g), if (ordem == Ordem.NOME) Ordem.NOME else Ordem.MEU_JEITO))
            else -> null
        }
    }
    val ordenadas = if (ordem == Ordem.NOME) todas.sortedBy { simples(it.nome) } else todas
    val q = simples(busca)
    if (q.isEmpty()) return ordenadas
    return ordenadas.filter { e ->
        when (e) {
            is Entrada.Solta -> q in simples(e.pack.name)
            is Entrada.Grupo -> q in simples(e.nome) || e.packs.any { q in simples(it.name) }
        }
    }
}
