package com.byfooglesframes.eirmena.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.byfooglesframes.eirmena.EirmenaViewModel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import com.byfooglesframes.eirmena.ciclo.Ciclos
import com.byfooglesframes.eirmena.datos.Animo
import com.byfooglesframes.eirmena.datos.EtapaVida
import com.byfooglesframes.eirmena.datos.Moco
import com.byfooglesframes.eirmena.datos.Test
import com.byfooglesframes.eirmena.datos.Flujo
import com.byfooglesframes.eirmena.datos.Metodo
import com.byfooglesframes.eirmena.datos.Metodos
import com.byfooglesframes.eirmena.datos.Nivel
import com.byfooglesframes.eirmena.datos.Relacion
import com.byfooglesframes.eirmena.datos.Sintoma
import com.byfooglesframes.eirmena.datos.ZonaDolor
import com.byfooglesframes.eirmena.datos.Medicamento
import java.time.LocalDate

/** Hoja para anotar todo lo de un día: sangrado, síntomas, ánimo, energía, sueño, deseo y relaciones. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HojaDia(vm: EirmenaViewModel, fecha: LocalDate, alCerrar: () -> Unit) {
    val datos by vm.datos.collectAsState()
    var r by remember(fecha) { mutableStateOf(datos.dia(fecha)) }
    val metodo = datos.ajustes.anticonceptivo

    // Si se marca sangrado en un día sin período cerca, se ofrece completar los días siguientes.
    val esInicio = r.flujo?.cuentaComoPeriodo == true &&
        (1L..3L).none { datos.dias[fecha.minusDays(it)]?.flujo?.cuentaComoPeriodo == true } &&
        datos.dias[fecha.plusDays(1)]?.flujo == null
    val diasHastaHoy = (LocalDate.now().toEpochDay() - fecha.toEpochDay()).toInt() + 1
    val completables = minOf(datos.ajustes.periodoHabitual, diasHastaHoy)
    var completar by remember(fecha) { mutableStateOf(true) }
    val etapa = datos.ajustes.etapa
    var verFertilidad by remember(fecha) {
        mutableStateOf(etapa == EtapaVida.BUSCO_EMBARAZO || r.temperatura != null || r.moco != null || r.testOvulacion != null || r.testEmbarazo != null)
    }
    var textoTemp by remember(fecha) { mutableStateOf(r.temperatura?.let { "%.2f".format(it).replace('.', ',') } ?: "") }
    val tempValida = textoTemp.isBlank() || textoTemp.replace(',', '.').toDoubleOrNull()?.let { it in 35.0..38.5 } == true
    var ofrecerEmbarazo by remember(fecha) { mutableStateOf(false) }
    val peri = etapa == EtapaVida.PERIMENOPAUSIA
    var verCuerpo by remember(fecha) {
        mutableStateOf(peri || etapa == EtapaVida.EMBARAZO || r.peso != null || r.presionAlta != null || r.horasSueno != null || r.sofocos != null)
    }
    var textoPeso by remember(fecha) { mutableStateOf(r.peso?.let { decimal(it) } ?: "") }
    var textoAlta by remember(fecha) { mutableStateOf(r.presionAlta?.toString() ?: "") }
    var textoBaja by remember(fecha) { mutableStateOf(r.presionBaja?.toString() ?: "") }
    var textoSueno by remember(fecha) { mutableStateOf(r.horasSueno?.let { decimal(it) } ?: "") }
    val peso = leerDecimal(textoPeso)
    val horas = leerDecimal(textoSueno)
    val alta = textoAlta.toIntOrNull()
    val baja = textoBaja.toIntOrNull()
    val pesoValido = textoPeso.isBlank() || peso?.let { it in 20.0..300.0 } == true
    val suenoValido = textoSueno.isBlank() || horas?.let { it in 0.0..24.0 } == true
    val presionValida = (textoAlta.isBlank() && textoBaja.isBlank()) ||
        (alta != null && baja != null && alta in 50..260 && baja in 30..180 && alta > baja)

    ModalBottomSheet(
        onDismissRequest = alCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Colores.Tarjeta,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(Fechas.conSemana(fecha), style = MaterialTheme.typography.titleLarge, color = Colores.Vino)

            Titulo("Sangrado")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Opcion("Nada", r.flujo == null) { r = r.copy(flujo = null) }
                Flujo.entries.forEach { f -> Opcion(f.nombre, r.flujo == f) { r = r.copy(flujo = f) } }
            }
            if (esInicio && completables > 1) {
                Casilla("Es el primer día: marcar también los ${completables - 1} días siguientes", completar) { completar = it }
            }

            if (metodo.metodo == Metodo.PASTILLA && Metodos.estado(metodo, fecha)?.tomaPastilla == true) {
                Separador()
                Casilla("Tomé la pastilla anticonceptiva", r.pastillaTomada) { r = r.copy(pastillaTomada = it) }
            }

            Separador()
            Titulo("Síntomas")
            val sintomas = Sintoma.entries.filter { !it.soloPerimenopausia || etapa == EtapaVida.PERIMENOPAUSIA || it in r.sintomas }
            Multiple(sintomas, r.sintomas, { it.nombre }) { r = r.copy(sintomas = it) }

            Separador()
            Titulo("Dolor")
            Text("Del 0 (nada) al 10 (el peor que te imagines)", style = MaterialTheme.typography.bodySmall, color = Colores.TextoSuave)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..10).forEach { n -> Opcion("$n", r.dolor == n) { r = r.copy(dolor = if (r.dolor == n) null else n) } }
            }
            if ((r.dolor ?: 0) > 0 || r.zonasDolor.isNotEmpty() || r.medicamentos.isNotEmpty()) {
                Text("¿Dónde?", style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave)
                Multiple(ZonaDolor.entries, r.zonasDolor, { it.nombre }) { r = r.copy(zonasDolor = it) }
                Text("¿Tomaste algo?", style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave)
                Multiple(Medicamento.entries, r.medicamentos, { it.nombre }) { r = r.copy(medicamentos = it) }
            }

            Separador()
            Titulo("Ánimo")
            Multiple(Animo.entries, r.animo, { it.nombre }) { r = r.copy(animo = it) }

            Separador()
            Escala("Energía", r.energia, listOf("Poca", "Normal", "Mucha")) { r = r.copy(energia = it) }
            Escala("Sueño", r.sueno, listOf("Mal", "Regular", "Bien")) { r = r.copy(sueno = it) }
            Escala("Deseo sexual", r.deseo, listOf("Bajo", "Normal", "Alto")) { r = r.copy(deseo = it) }

            Separador()
            Titulo("Sexo")
            Multiple(Relacion.entries, r.relaciones, { it.nombre }) { r = r.copy(relaciones = it) }
            Casilla("Tomé anticoncepción de emergencia", r.pastillaEmergencia) { r = r.copy(pastillaEmergencia = it) }
            if (r.pastillaEmergencia) {
                Text(
                    "La pastilla de emergencia puede adelantar o atrasar unos días el próximo período.",
                    style = MaterialTheme.typography.bodySmall, color = Colores.TextoSuave,
                )
            }

            Separador()
            Row(Modifier.fillMaxWidth().clickable { verFertilidad = !verFertilidad }, verticalAlignment = Alignment.CenterVertically) {
                Text("Fertilidad y tests", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(if (verFertilidad) "▴" else "▾", style = MaterialTheme.typography.titleMedium, color = Colores.TextoSuave)
            }
            if (verFertilidad) {
                OutlinedTextField(
                    value = textoTemp,
                    onValueChange = { textoTemp = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5) },
                    label = { Text("Temperatura basal (°C)") },
                    placeholder = { Text("36,45") },
                    isError = !tempValida,
                    supportingText = { Text(if (tempValida) "Al despertar, antes de levantarte." else "Tiene que estar entre 35 y 38,5 °C.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                )
                Text("Flujo", style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Moco.entries.forEach { m -> Opcion(m.nombre, r.moco == m) { r = r.copy(moco = if (r.moco == m) null else m) } }
                }
                Text("Test de ovulación", style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Test.entries.forEach { t -> Opcion(t.nombre, r.testOvulacion == t) { r = r.copy(testOvulacion = if (r.testOvulacion == t) null else t) } }
                }
                Text("Test de embarazo", style = MaterialTheme.typography.bodyMedium, color = Colores.TextoSuave)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Test.entries.forEach { t -> Opcion(t.nombre, r.testEmbarazo == t) { r = r.copy(testEmbarazo = if (r.testEmbarazo == t) null else t) } }
                }
            }

            Separador()
            Row(Modifier.fillMaxWidth().clickable { verCuerpo = !verCuerpo }, verticalAlignment = Alignment.CenterVertically) {
                Text(if (peri) "Sofocos, sueño y cuerpo" else "Cuerpo y sueño", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(if (verCuerpo) "▴" else "▾", style = MaterialTheme.typography.titleMedium, color = Colores.TextoSuave)
            }
            if (verCuerpo) {
                if (peri || r.sofocos != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Sofocos hoy", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { r = r.copy(sofocos = ((r.sofocos ?: 0) - 1).takeIf { it >= 0 }) }, enabled = r.sofocos != null) { Text("−") }
                        Text("${r.sofocos ?: "–"}", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
                        TextButton(onClick = { r = r.copy(sofocos = ((r.sofocos ?: 0) + 1).coerceAtMost(99)) }) { Text("+") }
                    }
                }
                CampoNumero(textoSueno, { textoSueno = filtrarDecimal(it) }, "Horas de sueño", "7,5", suenoValido, "Entre 0 y 24.")
                CampoNumero(textoPeso, { textoPeso = filtrarDecimal(it) }, "Peso (kg)", "62,5", pesoValido, "Revisá el número.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoNumero(textoAlta, { textoAlta = it.filter(Char::isDigit).take(3) }, "Presión máxima", "120", presionValida, null, Modifier.weight(1f), decimal = false)
                    CampoNumero(textoBaja, { textoBaja = it.filter(Char::isDigit).take(3) }, "Mínima", "80", presionValida, null, Modifier.weight(1f), decimal = false)
                }
                if (!presionValida) {
                    Text("Completá las dos: la máxima (por ejemplo 120) y la mínima (por ejemplo 80).", style = MaterialTheme.typography.bodySmall, color = Colores.TerracotaOscura)
                } else if (alta != null && baja != null && (alta >= 140 || baja >= 90)) {
                    Text(
                        if (etapa == EtapaVida.EMBARAZO) "140/90 o más en el embarazo: consultá hoy mismo, aunque te sientas bien."
                        else "Es una presión alta. Si se repite en otras mediciones, consultalo.",
                        style = MaterialTheme.typography.bodySmall, color = Colores.TerracotaOscura,
                    )
                }
            }

            Separador()
            OutlinedTextField(
                value = r.nota,
                onValueChange = { r = r.copy(nota = it.take(2000)) },
                label = { Text("Nota (opcional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
            )

            Button(
                enabled = tempValida && pesoValido && suenoValido && presionValida,
                onClick = {
                    if (esInicio && completar && completables > 1) vm.empezoPeriodo(fecha)
                    val temp = textoTemp.replace(',', '.').toDoubleOrNull()
                    vm.guardarDia(
                        r.copy(
                            nota = r.nota.trim(), temperatura = temp, peso = peso, horasSueno = horas,
                            presionAlta = alta.takeIf { baja != null }, presionBaja = baja.takeIf { alta != null },
                            // Sin dolor no tiene sentido guardar zonas (los remedios sí, por si se tomaron igual).
                            zonasDolor = if (r.dolor == 0) emptySet() else r.zonasDolor,
                        )
                    )
                    // Un test positivo nuevo: se ofrece (sin insistir) pasar al modo embarazo.
                    val nuevoPositivo = r.testEmbarazo == Test.POSITIVO && datos.dia(fecha).testEmbarazo != Test.POSITIVO
                    if (nuevoPositivo && etapa != EtapaVida.EMBARAZO) ofrecerEmbarazo = true else alCerrar()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Guardar") }
        }
    }

    if (ofrecerEmbarazo) {
        DialogoTestPositivo(
            alActivar = {
                // La última menstruación anotada es la mejor estimación de la FUM.
                val fum = Ciclos.predecir(datos).ultimoInicio ?: fecha.minusDays(28)
                vm.empezarEmbarazo(fum)
                alCerrar()
            },
            alCerrar = alCerrar,
        )
    }
}

@Composable
private fun DialogoTestPositivo(alActivar: () -> Unit, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Test positivo") },
        text = {
            Text(
                "Si querés, Eirmena puede acompañarte semana a semana con el modo embarazo. Sea cual sea tu decisión, en " +
                    "Aprender → Asistente de retraso tenés información sobre los próximos pasos y la línea 0800 222 3444."
            )
        },
        confirmButton = { TextButton(onClick = alActivar) { Text("Activar modo embarazo") } },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Ahora no") } },
        containerColor = Colores.Tarjeta,
    )
}

private fun decimal(v: Double): String = (if (v % 1.0 == 0.0) "${v.toInt()}" else "$v").replace('.', ',')
private fun leerDecimal(t: String): Double? = t.replace(',', '.').toDoubleOrNull()
private fun filtrarDecimal(t: String): String = t.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5)

@Composable
private fun CampoNumero(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: String,
    ejemplo: String,
    valido: Boolean,
    error: String?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    decimal: Boolean = true,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { Text(etiqueta) },
        placeholder = { Text(ejemplo) },
        isError = !valido,
        supportingText = if (!valido && error != null) ({ Text(error) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
    )
}

@Composable
private fun Titulo(texto: String) = Text(texto, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Separador() = HorizontalDivider(color = Colores.Linea)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Multiple(opciones: List<T>, elegidas: Set<T>, nombre: (T) -> String, alCambiar: (Set<T>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opciones.forEach { o ->
            Opcion(nombre(o), o in elegidas) { alCambiar(if (o in elegidas) elegidas - o else elegidas + o) }
        }
    }
}

@Composable
private fun Escala(titulo: String, valor: Nivel?, nombres: List<String>, alCambiar: (Nivel?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Titulo(titulo)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Nivel.entries.forEachIndexed { i, n ->
                // Tocar el elegido lo desmarca.
                Opcion(nombres[i], valor == n) { alCambiar(if (valor == n) null else n) }
            }
        }
    }
}

@Composable
private fun Casilla(texto: String, valor: Boolean, alCambiar: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = valor, onCheckedChange = alCambiar,
            colors = CheckboxDefaults.colors(checkedColor = Colores.Terracota),
        )
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Opcion(texto: String, elegida: Boolean, alTocar: () -> Unit) {
    FilterChip(
        selected = elegida,
        onClick = alTocar,
        label = { Text(texto) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Colores.Terracota,
            selectedLabelColor = Color.White,
        ),
    )
}
