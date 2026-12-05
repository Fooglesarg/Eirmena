package com.byfooglesframes.eirmena.datos

import java.text.Normalizer
import java.time.LocalDate

data class Resultado(val fecha: LocalDate, val coincidencia: String)

/** Búsqueda sin tildes ni mayúsculas: "colicos" encuentra "Cólicos". */
object Busqueda {
    fun normalizar(t: String): String =
        Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    /** Días que coinciden, del más nuevo al más viejo. */
    fun buscar(datos: Datos, consulta: String): List<Resultado> {
        val q = normalizar(consulta.trim())
        if (q.length < 2) return emptyList()
        return datos.dias.values.sortedByDescending { it.fecha }.mapNotNull { r ->
            val etiquetas = etiquetas(r).filter { normalizar(it).contains(q) }
            val nota = normalizar(r.nota).indexOf(q).takeIf { it >= 0 }?.let { recorte(r.nota, it, q.length) }
            when {
                nota != null && etiquetas.isNotEmpty() -> Resultado(r.fecha, etiquetas.joinToString(" · ") + " — " + nota)
                nota != null -> Resultado(r.fecha, nota)
                etiquetas.isNotEmpty() -> Resultado(r.fecha, etiquetas.joinToString(" · "))
                else -> null
            }
        }
    }

    /** Lo que se marcó más veces, para tocar y buscar. */
    fun frecuentes(datos: Datos, cuantos: Int = 8): List<String> =
        datos.dias.values.flatMap { r -> r.sintomas.map { it.nombre } + r.medicamentos.map { it.nombre } + r.zonasDolor.map { it.nombre } }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(cuantos).map { it.key }

    private fun etiquetas(r: RegistroDia): List<String> = buildList {
        r.flujo?.let { add("Sangrado ${it.nombre.lowercase()}") }
        addAll(r.sintomas.map { it.nombre })
        addAll(r.animo.map { it.nombre })
        r.dolor?.takeIf { it > 0 }?.let { add("Dolor $it/10") }
        addAll(r.zonasDolor.map { "Dolor: ${it.nombre.lowercase()}" })
        addAll(r.medicamentos.map { it.nombre })
        if (r.pastillaEmergencia) add("Anticoncepción de emergencia")
        r.testEmbarazo?.let { add("Test de embarazo ${it.nombre.lowercase()}") }
        r.testOvulacion?.let { add("Test de ovulación ${it.nombre.lowercase()}") }
        r.sofocos?.let { add("$it sofocos") }
    }

    /** Un pedazo de la nota alrededor de lo encontrado. */
    private fun recorte(nota: String, en: Int, largo: Int): String {
        // La normalización no cambia la cantidad de letras base, así que las posiciones se pueden usar en la nota original.
        val desde = (en - 40).coerceIn(0, nota.length)
        val hasta = (en + largo + 60).coerceAtMost(nota.length)
        return (if (desde > 0) "…" else "") + nota.substring(desde, hasta).replace('\n', ' ') + (if (hasta < nota.length) "…" else "")
    }
}
