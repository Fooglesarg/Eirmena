package com.byfooglesframes.eirmena.educacion

import com.byfooglesframes.eirmena.datos.Contraccion
import com.byfooglesframes.eirmena.datos.SesionMovimientos
import java.time.Duration
import java.time.LocalDateTime

/** Resumen de las contracciones de la última hora. Duración e intervalo en segundos. */
data class ResumenContracciones(
    val cantidad: Int,
    val duracionPromedio: Long?,
    /** De inicio a inicio. */
    val intervaloPromedio: Long?,
    /** Cada 5 minutos o menos, de 1 minuto o más, durante al menos 1 hora. */
    val regla511: Boolean,
)

/**
 * Cuentas del contador de contracciones y del de movimientos. Solo ordenan lo que anota la persona:
 * las indicaciones de cuándo ir las da siempre su equipo de salud.
 */
object Contadores {
    const val META_MOVIMIENTOS = 10

    fun duracion(c: Contraccion): Long? = c.fin?.let { Duration.between(c.inicio, it).seconds }

    /** Intervalo de cada contracción con la anterior (de inicio a inicio), en segundos. */
    fun intervalos(lista: List<Contraccion>): List<Long?> =
        lista.mapIndexed { i, c -> if (i == 0) null else Duration.between(lista[i - 1].inicio, c.inicio).seconds }

    fun resumen(lista: List<Contraccion>, ahora: LocalDateTime = LocalDateTime.now()): ResumenContracciones {
        val hora = lista.filter { it.inicio >= ahora.minusHours(1) && it.fin != null }
        val duraciones = hora.mapNotNull(::duracion)
        val entre = hora.zipWithNext { a, b -> Duration.between(a.inicio, b.inicio).seconds }
        // Para la regla 5-1-1 hace falta una hora entera de registros: la primera tiene que tener casi una hora.
        val cubreUnaHora = hora.firstOrNull()?.let { Duration.between(it.inicio, ahora).toMinutes() >= 55 } == true
        val regla = cubreUnaHora && hora.size >= 10 && entre.isNotEmpty() && entre.all { it <= 5 * 60 } &&
            duraciones.isNotEmpty() && duraciones.average() >= 55
        return ResumenContracciones(
            cantidad = hora.size,
            duracionPromedio = duraciones.takeIf { it.isNotEmpty() }?.average()?.toLong(),
            intervaloPromedio = entre.takeIf { it.isNotEmpty() }?.average()?.toLong(),
            regla511 = regla,
        )
    }

    /** Minutos que llevó la sesión (o lleva, si sigue abierta). */
    fun minutos(s: SesionMovimientos, ahora: LocalDateTime = LocalDateTime.now()): Long =
        Duration.between(s.inicio, s.fin ?: ahora).toMinutes()

    /** "1 min 05 s", "45 s" */
    fun texto(segundos: Long): String {
        val m = segundos / 60
        val s = segundos % 60
        return if (m == 0L) "$s s" else "$m min %02d s".format(s)
    }
}
