package com.byfooglesframes.eirmena.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.byfooglesframes.eirmena.EirmenaViewModel
import com.byfooglesframes.eirmena.datos.RespaldoAuto
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Activar el respaldo semanal en una carpeta: primero se elige la carpeta y después la contraseña. */
@Composable
fun PantallaRespaldoAuto(vm: EirmenaViewModel, alVolver: () -> Unit) {
    val estado by vm.estadoAuto.collectAsState()
    val trabajando by vm.trabajando.collectAsState()
    var carpeta by remember { mutableStateOf<Uri?>(null) }
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> carpeta = uri }

    Subpantalla("Respaldo automático", alVolver) {
        Text(
            "Una vez por semana, cuando abrís Eirmena (o cuando suena un aviso), se guarda un respaldo cifrado en la carpeta " +
                "que elijas. Se conservan los últimos ${RespaldoAuto.CONSERVAR} y los más viejos se borran solos.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Tarjeta(color = Colores.CremaOscura) {
            Text("Ideas de carpeta", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
            Text(
                "• Una carpeta de Google Drive, Dropbox u otra nube que tengas instalada: así el respaldo sale del teléfono.\n" +
                    "• Una tarjeta SD.\n" +
                    "• Descargas: sirve si después lo copiás a otro lado, pero si se pierde el teléfono se pierde también.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Eirmena no se conecta a internet: si la carpeta es de una nube, la que sube el archivo es la app de esa nube.",
                style = MaterialTheme.typography.bodySmall, color = Colores.TextoSuave,
            )
        }

        if (estado.activo) {
            Tarjeta(color = Colores.SalviaClara) {
                Text("Activado", style = MaterialTheme.typography.titleMedium, color = Colores.Vino)
                Text("Carpeta: ${estado.carpeta}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    estado.ultimo?.let {
                        val dias = ChronoUnit.DAYS.between(it, LocalDate.now())
                        "Último respaldo: ${Fechas.larga(it)}" + when (dias) { 0L -> " (hoy)."; 1L -> " (ayer)."; else -> " (hace $dias días)." }
                    } ?: "Todavía no se guardó ninguno.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button(onClick = { vm.respaldarAhora() }, enabled = !trabajando, modifier = Modifier.fillMaxWidth()) { Text("Respaldar ahora") }
            OutlinedButton(onClick = { elegir.launch(null) }, modifier = Modifier.fillMaxWidth()) { Text("Cambiar carpeta o contraseña") }
            TextButton(onClick = { vm.desactivarRespaldoAuto() }) { Text("Desactivar", color = Colores.TerracotaOscura) }
        } else {
            Button(onClick = { elegir.launch(null) }, modifier = Modifier.fillMaxWidth()) { Text("Elegir carpeta y activar") }
        }

        Text(
            "Para recuperar tus datos: Ajustes → Importar respaldo, elegí el archivo más nuevo (Eirmena-auto-…) y escribí la " +
                "contraseña. Anotala en un lugar seguro: sin ella el respaldo no se puede abrir.",
            style = MaterialTheme.typography.bodySmall, color = Colores.TextoSuave,
        )
    }

    carpeta?.let { c ->
        DialogoContrasenaNueva(
            alConfirmar = { contrasena -> vm.activarRespaldoAuto(c, contrasena); carpeta = null },
            alCancelar = { carpeta = null },
            boton = "Activar",
        )
    }
}
