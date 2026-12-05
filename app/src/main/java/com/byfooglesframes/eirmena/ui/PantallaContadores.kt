package com.byfooglesframes.eirmena.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.byfooglesframes.eirmena.EirmenaViewModel
import com.byfooglesframes.eirmena.educacion.Contadores
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val horaCorta = DateTimeFormatter.ofPattern("HH:mm")

/** Reloj que se actualiza cada segundo mientras la pantalla está abierta. */
@Composable
private fun ahora(): LocalDateTime {
    var t by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            t = LocalDateTime.now()
        }
    }
    return t
}

@Composable
private fun BotonGrande(texto: String, detalle: String, activo: Boolean, alTocar: () -> Unit) {
    val vibrar = LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.size(220.dp).clip(CircleShape)
                .background(if (activo) Colores.Vino else Colores.Terracota)
                .clickable { vibrar.performHapticFeedback(HapticFeedbackType.LongPress); alTocar() }
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            Text(texto, style = MaterialTheme.typography.titleLarge, color = Colores.Crema, textAlign = TextAlign.Center)
            Text(detalle, style = MaterialTheme.typography.bodyMedium, color = Colores.RosaClaro, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun PantallaContracciones(vm: EirmenaViewModel, alVolver: () -> Unit, abrirArticulo: (String) -> Unit) {
    val datos by vm.datos.collectAsState()
    val t = ahora()
    val lista = datos.contracciones
    val enCurso = lista.lastOrNull()?.takeIf { it.fin == null }
    val resumen = Contadores.resumen(lista, t)
    val intervalos = Contadores.intervalos(lista)
    var borrar by remember { mutableStateOf(false) }

    Subpantalla("Contracciones", alVolver) {
        BotonGrande(
            if (enCurso != null) "Terminó" else "Empezó una contracción",
            if (enCurso != null) Contadores.texto(Duration.between(enCurso.inicio, t).seconds)
            else lista.lastOrNull()?.let { "La última fue hace ${Contadores.texto(Duration.between(it.inicio, t).seconds)}" } ?: "Tocá cuando empiece",
            activo = enCurso != null,
            alTocar = { vm.tocarContraccion() },
        )

        if (resumen.cantidad > 0) {
            Tarjeta(color = if (resumen.regla511) Colores.RosaClaro else Colores.Tarjeta) {
                Text("Última hora", style = MaterialTheme.typography.labelLarge, color = Colores.TextoSuave)
                Text(
                    "${resumen.cantidad} contracciones" +
                        (resumen.intervaloPromedio?.let { " · cada ${Contadores.texto(it)}" } ?: "") +
                        (resumen.duracionPromedio?.let { " · duran ${Contadores.texto(it)}" } ?: ""),
                    style = MaterialTheme.typography.titleMedium, color = Colores.Vino,
                )
                if (resumen.regla511) {
                    Text(
                        "Hace una hora que vienen cada 5 minutos o menos y duran alrededor de un minuto. Si es tu primer parto, " +
                            "suele ser el momento de ir. Seguí lo que te indicó tu equipo de salud.",
                        style = MaterialTheme.typography.bodyMedium, color = Colores.TerracotaOscura,
                    )
                }
            }
        }

        Tarjeta(color = Colores.CremaOscura) {
            Text("Cuándo ir", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
            Text(
                "Una guía común es la regla 5-1-1: contracciones cada 5 minutos, de 1 minuto, durante 1 hora. Si no es tu " +
                    "primer parto o vivís lejos, puede que te indiquen ir antes.\n\nAndá a la guardia sin esperar si rompés " +
                    "bolsa, tenés sangrado, el bebé se mueve menos, o tenés contracciones regulares antes de la semana 37.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { abrirArticulo("alarma-embarazo") }) { Text("Señales de alarma") }
        }

        if (lista.isNotEmpty()) {
            Text("Registro", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
            lista.indices.reversed().take(40).forEach { i ->
                val c = lista[i]
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Colores.Tarjeta).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(horaCorta.format(c.inicio), style = MaterialTheme.typography.labelLarge, color = Colores.TextoSuave)
                    Text(
                        "Duró " + (Contadores.duracion(c)?.let(Contadores::texto) ?: "…") +
                            (intervalos[i]?.takeIf { it < 3 * 3600 }?.let { " · ${Contadores.texto(it)} desde la anterior" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            OutlinedButton(onClick = { borrar = true }, modifier = Modifier.fillMaxWidth()) { Text("Borrar el registro") }
        }
    }

    if (borrar) {
        AlertDialog(
            onDismissRequest = { borrar = false },
            title = { Text("¿Borrar las contracciones?") },
            text = { Text("Se borra todo el registro de contracciones.") },
            confirmButton = { TextButton(onClick = { vm.borrarContracciones(); borrar = false }) { Text("Borrar", color = Colores.TerracotaOscura) } },
            dismissButton = { TextButton(onClick = { borrar = false }) { Text("Cancelar") } },
            containerColor = Colores.Tarjeta,
        )
    }
}

@Composable
fun PantallaMovimientos(vm: EirmenaViewModel, alVolver: () -> Unit, abrirArticulo: (String) -> Unit) {
    val datos by vm.datos.collectAsState()
    val t = ahora()
    val sesion = datos.movimientos.lastOrNull()?.takeIf { it.fin == null }
    val terminadas = datos.movimientos.filter { it.fin != null }.reversed()
    val recien = terminadas.firstOrNull()?.takeIf { Duration.between(it.fin, t).toMinutes() < 10 }
    var borrar by remember { mutableStateOf(false) }

    Subpantalla("Movimientos del bebé", alVolver) {
        if (sesion != null) {
            BotonGrande(
                "Se movió",
                "${sesion.cantidad} de ${Contadores.META_MOVIMIENTOS} · ${Contadores.texto(Duration.between(sesion.inicio, t).seconds)}",
                activo = true,
                alTocar = { vm.sumarMovimiento() },
            )
            OutlinedButton(onClick = { vm.terminarMovimientos() }, modifier = Modifier.fillMaxWidth()) { Text("Terminar ahora") }
            if (Duration.between(sesion.inicio, t).toMinutes() >= 120 && sesion.cantidad < Contadores.META_MOVIMIENTOS) {
                Text(
                    "Pasaron 2 horas y contaste menos de ${Contadores.META_MOVIMIENTOS}. Consultá hoy mismo en tu centro de salud o en la guardia.",
                    style = MaterialTheme.typography.bodyMedium, color = Colores.TerracotaOscura,
                )
            }
        } else {
            recien?.let { s ->
                Tarjeta(color = Colores.SalviaClara) {
                    Text(
                        if (s.cantidad >= Contadores.META_MOVIMIENTOS) "${s.cantidad} movimientos en ${Contadores.minutos(s)} minutos"
                        else "${s.cantidad} movimientos en ${Contadores.minutos(s)} minutos (terminaste antes de llegar a ${Contadores.META_MOVIMIENTOS})",
                        style = MaterialTheme.typography.titleMedium, color = Colores.Vino,
                    )
                }
            }
            Button(
                onClick = { vm.empezarMovimientos() },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Colores.Terracota),
            ) { Text("Empezar a contar") }
        }

        Tarjeta(color = Colores.CremaOscura) {
            Text("Cómo usarlo", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
            Text(
                "Desde la semana 28, elegí un momento en que el bebé suele estar activo, acostate de costado y tocá \"Se movió\" con " +
                    "cada patada, giro o empujón. Una referencia común es sentir 10 movimientos en 2 horas.\n\nLo más importante " +
                    "es que conozcas su patrón: si notás que se mueve menos que de costumbre, o deja de moverse, no esperes al día " +
                    "siguiente y consultá en la guardia ese mismo día.",
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = { abrirArticulo("alarma-embarazo") }) { Text("Señales de alarma") }
        }

        if (terminadas.isNotEmpty()) {
            Text("Anteriores", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
            terminadas.take(30).forEach { s ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Colores.Tarjeta).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("${Fechas.corta(s.inicio.toLocalDate())} ${horaCorta.format(s.inicio)}", style = MaterialTheme.typography.labelLarge, color = Colores.TextoSuave)
                    Text("${s.cantidad} en ${Contadores.minutos(s)} min", style = MaterialTheme.typography.bodyMedium)
                }
            }
            OutlinedButton(onClick = { borrar = true }, modifier = Modifier.fillMaxWidth()) { Text("Borrar el registro") }
        }
    }

    if (borrar) {
        AlertDialog(
            onDismissRequest = { borrar = false },
            title = { Text("¿Borrar los movimientos?") },
            text = { Text("Se borra todo el registro de movimientos.") },
            confirmButton = { TextButton(onClick = { vm.borrarMovimientos(); borrar = false }) { Text("Borrar", color = Colores.TerracotaOscura) } },
            dismissButton = { TextButton(onClick = { borrar = false }) { Text("Cancelar") } },
            containerColor = Colores.Tarjeta,
        )
    }
}
