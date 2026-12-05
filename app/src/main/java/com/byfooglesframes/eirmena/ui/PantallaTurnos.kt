package com.byfooglesframes.eirmena.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.byfooglesframes.eirmena.EirmenaViewModel
import com.byfooglesframes.eirmena.datos.EtapaVida
import com.byfooglesframes.eirmena.datos.TipoTurno
import com.byfooglesframes.eirmena.datos.Turno
import com.byfooglesframes.eirmena.educacion.Gestacion
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Turnos médicos con aviso el día antes y el mismo día. */
@Composable
fun PantallaTurnos(vm: EirmenaViewModel, alVolver: () -> Unit, abrirAvisos: () -> Unit) {
    val datos by vm.datos.collectAsState()
    val hoy = LocalDate.now()
    var editando by remember { mutableStateOf<Turno?>(null) }
    val proximos = datos.turnos.filter { !it.hecho && it.fecha >= hoy }
    val pasados = datos.turnos.filter { it.hecho || it.fecha < hoy }.sortedByDescending { it.fecha }
    val embarazo = datos.ajustes.embarazo?.takeIf { datos.ajustes.etapa == EtapaVida.EMBARAZO && it.fin == null }

    Subpantalla("Turnos médicos", alVolver) {
        Button(onClick = { editando = Turno(UUID.randomUUID().toString(), hoy.plusDays(7)) }, modifier = Modifier.fillMaxWidth()) {
            Text("Agregar un turno")
        }
        if (!datos.ajustes.avisos.turnos) {
            Tarjeta(color = Colores.CremaOscura) {
                Text("Los avisos de turnos están apagados.", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = abrirAvisos) { Text("Activarlos en Avisos") }
            }
        }

        // En el embarazo se sugieren los controles que tocan ahora o pronto.
        embarazo?.let { e ->
            val semana = Gestacion.semanas(e.fum, hoy)
            val sugeridos = Gestacion.controles.filter { it.hasta >= semana && it.desde <= semana + 4 }
                .filter { c -> datos.turnos.none { it.nota.startsWith(c.titulo) } }
            if (sugeridos.isNotEmpty()) {
                Text("Para tu embarazo", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
                sugeridos.forEach { c ->
                    Tarjeta(color = Colores.RosaClaro) {
                        Text(c.titulo, style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
                        Text("Semanas ${c.desde} a ${c.hasta}. ${c.texto}", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = {
                            val tipo = when {
                                c.titulo.startsWith("Vacuna") -> TipoTurno.VACUNA
                                c.titulo.startsWith("Ecografía") -> TipoTurno.ECOGRAFIA
                                c.titulo.startsWith("Prueba") || c.titulo.startsWith("Estudio") -> TipoTurno.ANALISIS
                                else -> TipoTurno.PRENATAL
                            }
                            val fecha = e.fum.plusWeeks(c.desde.toLong()).let { if (it < hoy) hoy.plusDays(7) else it }
                            editando = Turno(UUID.randomUUID().toString(), fecha, tipo = tipo, nota = c.titulo)
                        }) { Text("Agendar") }
                    }
                }
            }
        }

        Text("Próximos", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
        if (proximos.isEmpty()) {
            Text(
                "No tenés turnos anotados. Un control ginecológico al año es una buena costumbre, y el PAP o test de VPH " +
                    "según te indiquen (en general cada 1 a 5 años, desde los 25).",
                style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave,
            )
        }
        proximos.forEach { t -> FilaTurno(t, hoy, alTocar = { editando = t }) }

        if (pasados.isNotEmpty()) {
            Text("Anteriores", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
            pasados.take(30).forEach { t -> FilaTurno(t, hoy, alTocar = { editando = t }) }
        }
    }

    editando?.let { t ->
        EditarTurno(
            t,
            esNuevo = datos.turnos.none { it.id == t.id },
            alGuardar = { vm.guardarTurno(it); editando = null },
            alBorrar = { vm.borrarTurno(t.id); editando = null },
            alCancelar = { editando = null },
        )
    }
}

@Composable
fun FilaTurno(t: Turno, hoy: LocalDate, alTocar: () -> Unit) {
    val faltan = ChronoUnit.DAYS.between(hoy, t.fecha)
    Tarjeta(color = if (t.hecho || faltan < 0) Colores.CremaOscura else Colores.Tarjeta) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.titulo, style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
                Text(
                    Fechas.conSemana(t.fecha) + (t.hora?.let { " · ${textoHora(it)}" } ?: "") +
                        when {
                            t.hecho -> " · hecho"
                            faltan == 0L -> " · hoy"
                            faltan == 1L -> " · mañana"
                            faltan in 2..30 -> " · en $faltan días"
                            else -> ""
                        },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (t.nota.isNotBlank()) Text(t.nota, style = MaterialTheme.typography.bodySmall, color = Colores.TextoSuave)
            }
            TextButton(onClick = alTocar) { Text("Editar") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditarTurno(inicial: Turno, esNuevo: Boolean, alGuardar: (Turno) -> Unit, alBorrar: () -> Unit, alCancelar: () -> Unit) {
    var t by remember { mutableStateOf(inicial) }
    var elegirFecha by remember { mutableStateOf(false) }
    var elegirHora by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text(if (esNuevo) "Nuevo turno" else "Turno") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TipoTurno.entries.forEach { tipo -> Chip(tipo.nombre, t.tipo == tipo) { t = t.copy(tipo = tipo) } }
                }
                OutlinedButton(onClick = { elegirFecha = true }, modifier = Modifier.fillMaxWidth()) { Text(Fechas.conSemana(t.fecha)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { elegirHora = true }, modifier = Modifier.weight(1f)) {
                        Text(t.hora?.let { "Hora: ${textoHora(it)}" } ?: "Agregar hora")
                    }
                    if (t.hora != null) TextButton(onClick = { t = t.copy(hora = null) }) { Text("Sin hora") }
                }
                OutlinedTextField(
                    value = t.nota,
                    onValueChange = { t = t.copy(nota = it.take(200)) },
                    label = { Text("Lugar, profesional o qué llevar") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )
                if (!esNuevo) {
                    Interruptor("Ya fui", null, t.hecho) { t = t.copy(hecho = it) }
                    TextButton(onClick = alBorrar) { Text("Borrar turno", color = Colores.TerracotaOscura) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { alGuardar(t.copy(nota = t.nota.trim())) }) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = alCancelar) { Text("Cancelar") } },
        containerColor = Colores.Tarjeta,
    )

    if (elegirFecha) {
        ElegirFecha("Fecha del turno", alElegir = { t = t.copy(fecha = it); elegirFecha = false }, alCancelar = { elegirFecha = false }, futuro = true, inicial = t.fecha)
    }
    if (elegirHora) {
        ElegirHora(t.hora ?: java.time.LocalTime.of(10, 0), alElegir = { t = t.copy(hora = it); elegirHora = false }, alCancelar = { elegirHora = false })
    }
}
