package com.byfooglesframes.eirmena.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.byfooglesframes.eirmena.EirmenaViewModel
import com.byfooglesframes.eirmena.datos.EtapaVida
import com.byfooglesframes.eirmena.datos.RegistroDia
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Colores de series validados (dataviz) sobre la tarjeta #FFFBF7. */
private val SerieA = Color(0xFFD9623B)
private val SerieB = Color(0xFF8A4FC4)

private fun numero(v: Double, decimales: Int = 1): String =
    if (decimales == 0 || v % 1.0 == 0.0) "${v.toInt()}" else "%.${decimales}f".format(v).replace('.', ',')

/** Peso, presión, horas de sueño y sofocos de los últimos días, en gráficos simples. */
@Composable
fun PantallaCuerpo(vm: EirmenaViewModel, alVolver: () -> Unit, abrirDia: (LocalDate) -> Unit) {
    val datos by vm.datos.collectAsState()
    val hoy = LocalDate.now()
    var dias by rememberSaveable { mutableStateOf(60) }
    val desde = hoy.minusDays(dias - 1L)
    val registros = remember(datos, dias) { datos.dias.values.filter { it.fecha in desde..hoy }.sortedBy { it.fecha } }
    val peri = datos.ajustes.etapa == EtapaVida.PERIMENOPAUSIA

    Subpantalla(if (peri) "Sofocos, sueño y cuerpo" else "Cuerpo y sueño", alVolver) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(30, 60, 180).forEach { n -> Chip(if (n == 180) "6 meses" else "$n días", dias == n) { dias = n } }
        }

        val sofocos = registros.mapNotNull { r -> r.sofocos?.let { r.fecha to it.toDouble() } }
        val sueno = registros.mapNotNull { r -> r.horasSueno?.let { r.fecha to it } }
        val peso = registros.mapNotNull { r -> r.peso?.let { r.fecha to it } }
        val presion = registros.filter { it.presionAlta != null && it.presionBaja != null }

        if (peri || sofocos.isNotEmpty()) {
            TarjetaGrafico(
                "Sofocos por día",
                if (sofocos.isEmpty()) null else "Promedio ${numero(sofocos.map { it.second }.average())} en los días anotados · máximo ${sofocos.maxOf { it.second }.toInt()}",
            ) { Grafico(desde, hoy, listOf(SerieDias("Sofocos", SerieA, sofocos)), barras = true, decimales = 0) }
        }
        TarjetaGrafico(
            "Horas de sueño",
            if (sueno.isEmpty()) null else "Promedio ${numero(sueno.map { it.second }.average())} h",
        ) { Grafico(desde, hoy, listOf(SerieDias("Sueño", SerieB, sueno)), barras = true, unidad = " h", minimo = 0.0) }
        TarjetaGrafico(
            "Peso",
            if (peso.size < 2) peso.lastOrNull()?.let { "Último: ${numero(it.second)} kg" }
            else "Último: ${numero(peso.last().second)} kg · cambio en el período: ${signo(peso.last().second - peso.first().second)} kg",
        ) { Grafico(desde, hoy, listOf(SerieDias("Peso", SerieA, peso)), barras = false, unidad = " kg") }
        TarjetaGrafico(
            "Presión arterial",
            presion.lastOrNull()?.let { "Última: ${it.presionAlta}/${it.presionBaja} mmHg" },
            leyenda = listOf("Máxima" to SerieA, "Mínima" to SerieB),
        ) {
            Grafico(
                desde, hoy,
                listOf(
                    SerieDias("Máxima", SerieA, presion.map { it.fecha to it.presionAlta!!.toDouble() }),
                    SerieDias("Mínima", SerieB, presion.map { it.fecha to it.presionBaja!!.toDouble() }),
                ),
                barras = false, unidad = " mmHg", decimales = 0, referencia = 140.0 to 90.0,
            )
        }
        if (presion.any { it.presionAlta!! >= 140 || it.presionBaja!! >= 90 }) {
            Text(
                "Las líneas punteadas marcan 140/90 mmHg. Si estás embarazada y tu presión llega a ese valor, consultá ese mismo día. " +
                    "Fuera del embarazo, si se repite en varias mediciones, pedí un turno.",
                style = MaterialTheme.typography.bodySmall, color = Colores.TerracotaOscura,
            )
        }

        Text("Tus registros", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
        val conDatos = registros.filter { it.peso != null || it.presionAlta != null || it.horasSueno != null || it.sofocos != null }.reversed()
        if (conDatos.isEmpty()) {
            Text(
                "Todavía no anotaste nada. Abrí cualquier día y completá la sección \"Cuerpo y sueño\".",
                style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave,
            )
        }
        conDatos.take(40).forEach { r -> FilaRegistro(r, alTocar = { abrirDia(r.fecha) }) }
        Text(
            "Eirmena no interpreta estos valores: son para que los veas y los lleves a la consulta.",
            style = MaterialTheme.typography.bodySmall, color = Colores.TextoSuave,
        )
    }
}

private fun signo(v: Double): String = (if (v > 0) "+" else if (v < 0) "−" else "") + numero(abs(v))

@Composable
private fun FilaRegistro(r: RegistroDia, alTocar: () -> Unit) {
    val partes = buildList {
        r.sofocos?.let { add("$it sofocos") }
        r.horasSueno?.let { add("${numero(it)} h de sueño") }
        r.peso?.let { add("${numero(it)} kg") }
        if (r.presionAlta != null && r.presionBaja != null) add("${r.presionAlta}/${r.presionBaja} mmHg")
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Colores.Tarjeta).clickable(onClick = alTocar).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(Fechas.corta(r.fecha), style = MaterialTheme.typography.labelLarge, color = Colores.TextoSuave)
        Text(partes.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TarjetaGrafico(
    titulo: String,
    resumen: String?,
    leyenda: List<Pair<String, Color>> = emptyList(),
    grafico: @Composable () -> Unit,
) {
    Tarjeta {
        Text(titulo, style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
        if (leyenda.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                leyenda.forEach { (nombre, color) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                        Text(nombre, style = MaterialTheme.typography.bodySmall, color = Colores.Texto)
                    }
                }
            }
        }
        if (resumen == null) {
            Text("Sin datos en este período.", style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave)
        } else {
            Text(resumen, style = MaterialTheme.typography.bodyMedium)
            grafico()
        }
    }
}

private data class SerieDias(val nombre: String, val color: Color, val puntos: List<Pair<LocalDate, Double>>)

/**
 * Gráfico de una sola escala: barras (una por día) o líneas con puntos. Tocar muestra el valor del día más
 * cercano. [referencia]: líneas punteadas opcionales (p. ej. 140/90 de presión).
 */
@Composable
private fun Grafico(
    desde: LocalDate,
    hasta: LocalDate,
    series: List<SerieDias>,
    barras: Boolean,
    unidad: String = "",
    decimales: Int = 1,
    minimo: Double? = null,
    referencia: Pair<Double, Double>? = null,
) {
    val total = ChronoUnit.DAYS.between(desde, hasta).toInt() + 1
    val todos = series.flatMap { s -> s.puntos.map { it.second } } + listOfNotNull(referencia?.first, referencia?.second)
    if (series.all { it.puntos.isEmpty() }) return
    val margen = ((todos.max() - todos.min()) * 0.15).coerceAtLeast(1.0)
    val bajo = minimo ?: (todos.min() - margen)
    val alto = todos.max() + margen
    var elegido by remember(series) { mutableStateOf<LocalDate?>(null) }
    val descripcion = series.joinToString(". ") { s ->
        "${s.nombre}: " + s.puntos.takeLast(5).joinToString { "${Fechas.corta(it.first)} ${numero(it.second, decimales)}$unidad" }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        elegido?.let { f ->
            val valores = series.mapNotNull { s -> s.puntos.firstOrNull { it.first == f }?.let { "${s.nombre.lowercase()} ${numero(it.second, decimales)}$unidad" } }
            Text(
                "${Fechas.corta(f)}: " + if (valores.isEmpty()) "sin dato" else valores.joinToString(" · "),
                style = MaterialTheme.typography.labelLarge, color = Colores.Texto,
            )
        }
        Canvas(
            Modifier.fillMaxWidth().height(150.dp)
                .semantics { contentDescription = descripcion }
                .pointerInput(series, total) {
                    detectTapGestures { p ->
                        val i = (p.x / size.width * total).toInt().coerceIn(0, total - 1)
                        val f = desde.plusDays(i.toLong())
                        // Se elige el día con dato más cercano al toque.
                        elegido = series.flatMap { it.puntos.map { pt -> pt.first } }
                            .minByOrNull { abs(ChronoUnit.DAYS.between(it, f)) }
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val porDia = w / total
            fun y(v: Double) = (h - (v - bajo) / (alto - bajo) * h).toFloat()
            fun x(f: LocalDate) = (ChronoUnit.DAYS.between(desde, f) + 0.5f) * porDia

            // Línea de base y referencias, recesivas.
            drawLine(Colores.Linea, Offset(0f, h), Offset(w, h), 1.dp.toPx())
            referencia?.let { (a, b) ->
                listOf(a, b).forEach { v ->
                    drawLine(
                        Colores.TextoSuave.copy(alpha = 0.6f), Offset(0f, y(v)), Offset(w, y(v)), 1.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                    )
                }
            }
            elegido?.let { f -> drawLine(Colores.Linea, Offset(x(f), 0f), Offset(x(f), h), 1.dp.toPx()) }

            series.forEach { s ->
                if (barras) {
                    val ancho = (porDia - 2.dp.toPx()).coerceAtLeast(1.5f)
                    s.puntos.forEach { (f, v) ->
                        val top = y(v)
                        val radio = minOf(4.dp.toPx(), ancho / 2)
                        drawRoundRect(s.color, Offset(x(f) - ancho / 2, top), Size(ancho, h - top), CornerRadius(radio))
                    }
                } else {
                    val camino = Path()
                    s.puntos.forEachIndexed { i, (f, v) -> if (i == 0) camino.moveTo(x(f), y(v)) else camino.lineTo(x(f), y(v)) }
                    drawPath(camino, s.color, style = Stroke(2.dp.toPx()))
                    s.puntos.forEach { (f, v) ->
                        drawCircle(Colores.Tarjeta, 5.dp.toPx(), Offset(x(f), y(v)))
                        drawCircle(s.color, 4.dp.toPx(), Offset(x(f), y(v)))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(Fechas.corta(desde), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = Colores.TextoSuave)
            Text(Fechas.corta(hasta), style = MaterialTheme.typography.labelSmall, color = Colores.TextoSuave)
        }
    }
}
