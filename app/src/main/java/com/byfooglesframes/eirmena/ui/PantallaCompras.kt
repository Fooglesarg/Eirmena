package com.byfooglesframes.eirmena.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.byfooglesframes.eirmena.EirmenaViewModel
import com.byfooglesframes.eirmena.ciclo.Ciclos
import com.byfooglesframes.eirmena.datos.ItemCompra
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val SUGERENCIAS = listOf(
    "Toallitas", "Tampones", "Copa menstrual", "Protectores diarios", "Bombacha menstrual",
    "Analgésico", "Bolsa de agua caliente", "Chocolate", "Té de manzanilla",
)

/** Lista de lo que hace falta para el período, con aviso unos días antes si falta algo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaCompras(vm: EirmenaViewModel, alVolver: () -> Unit, abrirAvisos: () -> Unit) {
    val datos by vm.datos.collectAsState()
    val hoy = LocalDate.now()
    var nuevo by rememberSaveable { mutableStateOf("") }
    val proximo = remember(datos) { Ciclos.predecir(datos, hoy).proximoInicio }
    val av = datos.ajustes.avisos
    val faltan = datos.compras.filter { it.falta }
    val tengo = datos.compras.filter { !it.falta }

    Subpantalla("Lista para el período", alVolver) {
        Tarjeta(color = Colores.CremaOscura) {
            Text(
                when {
                    proximo == null -> "Cuando anotes tu período, Eirmena te avisa antes si falta algo de esta lista."
                    !av.compras -> "El aviso de compras está apagado."
                    else -> {
                        val dias = ChronoUnit.DAYS.between(hoy, proximo.minusDays(av.diasCompras.toLong()))
                        "Te aviso ${Fechas.dias(av.diasCompras)} antes del período, si falta algo" +
                            if (dias > 0) " (el ${Fechas.larga(proximo.minusDays(av.diasCompras.toLong()))})." else "."
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!av.compras) TextButton(onClick = abrirAvisos) { Text("Activarlo en Avisos") }
            else Contador("Días de anticipación", av.diasCompras, 1..7) { v ->
                vm.cambiarAjustes { it.copy(avisos = it.avisos.copy(diasCompras = v)) }
            }
        }

        OutlinedTextField(
            value = nuevo,
            onValueChange = { nuevo = it.take(60) },
            label = { Text("Agregar algo") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.agregarCompra(nuevo); nuevo = "" }),
            trailingIcon = { TextButton(onClick = { vm.agregarCompra(nuevo); nuevo = "" }, enabled = nuevo.isNotBlank()) { Text("Sumar") } },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
        )
        val libres = SUGERENCIAS.filter { s -> datos.compras.none { it.texto.equals(s, true) } }
        if (libres.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                libres.forEach { s -> Chip("+ $s", false) { vm.agregarCompra(s) } }
            }
        }

        Text("Me falta", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
        if (faltan.isEmpty()) Text("Nada. ¡Todo listo!", style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave)
        faltan.forEach { FilaCompra(it, vm) }
        if (faltan.size > 1) OutlinedButton(onClick = { vm.comprasListas() }, modifier = Modifier.fillMaxWidth()) { Text("Ya compré todo") }

        if (tengo.isNotEmpty()) {
            Text("Ya tengo", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
            Text("Destildalo cuando se te termine.", style = MaterialTheme.typography.bodySmall, color = Colores.TextoSuave)
            tengo.forEach { FilaCompra(it, vm) }
        }
    }
}

@Composable
private fun FilaCompra(item: ItemCompra, vm: EirmenaViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = !item.falta,
            onCheckedChange = { tengo -> vm.marcarCompra(item.texto, falta = !tengo) },
            colors = CheckboxDefaults.colors(checkedColor = Colores.Salvia),
        )
        Text(
            item.texto, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            color = if (item.falta) Colores.Texto else Colores.TextoSuave,
            textDecoration = if (item.falta) null else TextDecoration.LineThrough,
        )
        IconButton(onClick = { vm.borrarCompra(item.texto) }) { Icon(Icons.Outlined.Close, "Quitar ${item.texto}", tint = Colores.TextoSuave) }
    }
}
