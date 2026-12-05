package com.byfooglesframes.eirmena.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.byfooglesframes.eirmena.EirmenaViewModel
import com.byfooglesframes.eirmena.datos.Busqueda
import java.time.LocalDate

/** Buscar en todo el historial: notas, síntomas, ánimo, dolor y remedios. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaBuscar(vm: EirmenaViewModel, alVolver: () -> Unit, abrirDia: (LocalDate) -> Unit) {
    val datos by vm.datos.collectAsState()
    var texto by rememberSaveable { mutableStateOf("") }
    val resultados = remember(datos, texto) { Busqueda.buscar(datos, texto) }
    val sugerencias = remember(datos) { Busqueda.frecuentes(datos) }

    Subpantalla("Buscar en tu historial", alVolver) {
        OutlinedTextField(
            value = texto,
            onValueChange = { texto = it.take(60) },
            label = { Text("¿Qué buscás?") },
            placeholder = { Text("migraña, ibuprofeno, viaje…") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        )
        if (texto.isBlank()) {
            if (sugerencias.isNotEmpty()) {
                Text("Lo que más anotaste", style = MaterialTheme.typography.labelLarge, color = Colores.TextoSuave)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sugerencias.forEach { s -> Chip(s, false) { texto = s } }
                }
            }
            Text(
                "Busca en tus notas y en todo lo que marcaste cada día: síntomas, ánimo, dónde te dolió y qué tomaste.",
                style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave,
            )
        } else {
            Text(
                when (resultados.size) {
                    0 -> "No encontré días con \"${texto.trim()}\"."
                    1 -> "1 día"
                    else -> "${resultados.size} días"
                },
                style = MaterialTheme.typography.labelLarge, color = Colores.TextoSuave,
            )
            resultados.take(200).forEach { r ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Colores.Tarjeta)
                        .clickable { abrirDia(r.fecha) }.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(Fechas.conSemana(r.fecha) + if (r.fecha.year != LocalDate.now().year) " de ${r.fecha.year}" else "",
                        style = MaterialTheme.typography.titleSmall, color = Colores.Vino)
                    Text(r.coincidencia, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
