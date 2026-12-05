package com.byfooglesframes.eirmena.widget

import com.byfooglesframes.eirmena.ciclo.Ciclos
import com.byfooglesframes.eirmena.datos.Datos
import com.byfooglesframes.eirmena.datos.EtapaVida
import com.byfooglesframes.eirmena.educacion.Gestacion
import java.time.LocalDate

/** Lo que muestra el widget: una línea arriba, un número grande y una línea abajo. */
data class TextoWidget(val arriba: String, val numero: String, val abajo: String)

object TextosWidget {
    /**
     * En modo discreto solo se ve un número (los días que faltan para el período, el día del período o la semana
     * de embarazo) y la palabra "días" o "semana": nadie que mire el teléfono sabe de qué se trata.
     */
    fun armar(datos: Datos, hoy: LocalDate = LocalDate.now()): TextoWidget {
        val a = datos.ajustes
        val discreto = a.widgetDiscreto
        val embarazo = a.embarazo?.takeIf { a.etapa == EtapaVida.EMBARAZO && it.fin == null }
        if (embarazo != null) {
            val semana = Gestacion.semanas(embarazo.fum, hoy)
            return if (discreto) TextoWidget("", "$semana", "semana")
            else TextoWidget("Embarazo", "$semana", "semana · faltan ${dias(java.time.temporal.ChronoUnit.DAYS.between(hoy, embarazo.fechaProbable).toInt().coerceAtLeast(0))}")
        }
        val p = Ciclos.predecir(datos, hoy)
        val h = Ciclos.hoy(datos, p, hoy) ?: return TextoWidget(if (discreto) "" else "Eirmena", "–", if (discreto) "" else "Anotá tu período")
        return when {
            h.diaDelPeriodo != null ->
                if (discreto) TextoWidget("", "${h.diaDelPeriodo}", "día") else TextoWidget("Período", "Día ${h.diaDelPeriodo}", "de tu período")
            h.retraso > 0 ->
                if (discreto) TextoWidget("", "+${h.retraso}", "días") else TextoWidget("Día ${h.diaDelCiclo}", "+${h.retraso}", "días de retraso")
            else ->
                if (discreto) TextoWidget("", "${h.diasParaProximo}", "días")
                else TextoWidget("Día ${h.diaDelCiclo} · ${h.fase.nombre.lowercase()}", "${h.diasParaProximo}", if (h.diasParaProximo == 1) "día para tu período" else "días para tu período")
        }
    }

    private fun dias(n: Int) = if (n == 1) "1 día" else "$n días"
}
