package com.byfooglesframes.eirmena.datos

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class EstadoRespaldoAuto(val activo: Boolean, val carpeta: String?, val ultimo: LocalDate?)

/**
 * Respaldo automático semanal: un archivo cifrado con contraseña (el mismo formato que "Exportar respaldo")
 * en una carpeta que elige la persona, por ejemplo una que se sincroniza con su nube o una tarjeta SD.
 *
 * La contraseña tiene que quedar guardada para poder cifrar sin preguntar: se guarda cifrada con una clave
 * del Keystore de Android, que nunca sale del teléfono. No va en los respaldos.
 * Se conservan los últimos [CONSERVAR] archivos; los más viejos se borran.
 */
class RespaldoAuto(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("respaldo_auto", Context.MODE_PRIVATE)
    private val archivoClave = File(app.filesDir, "respaldo_auto.key")

    fun estado(): EstadoRespaldoAuto {
        val carpeta = prefs.getString(CARPETA, null)
        return EstadoRespaldoAuto(
            activo = carpeta != null && archivoClave.exists(),
            carpeta = carpeta?.let { nombreCarpeta(Uri.parse(it)) },
            ultimo = prefs.getString(ULTIMO, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        )
    }

    /** true si está activo y pasaron [CADA_DIAS] días o más desde el último. */
    fun toca(hoy: LocalDate = LocalDate.now()): Boolean {
        val e = estado()
        return e.activo && (e.ultimo == null || ChronoUnit.DAYS.between(e.ultimo, hoy) >= CADA_DIAS)
    }

    fun activar(carpeta: Uri, contrasena: CharArray) {
        app.contentResolver.takePersistableUriPermission(
            carpeta, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        val bytes = String(contrasena).toByteArray(Charsets.UTF_8)
        val cifrador = Cipher.getInstance("AES/GCM/NoPadding")
        cifrador.init(Cipher.ENCRYPT_MODE, clave())
        archivoClave.writeBytes(cifrador.iv + cifrador.doFinal(bytes))
        bytes.fill(0)
        prefs.edit().putString(CARPETA, carpeta.toString()).remove(ULTIMO).apply()
    }

    fun desactivar() {
        prefs.getString(CARPETA, null)?.let { c ->
            runCatching {
                app.contentResolver.releasePersistableUriPermission(
                    Uri.parse(c), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        archivoClave.delete()
        prefs.edit().clear().apply()
    }

    /** Escribe un respaldo nuevo y borra los viejos. Devuelve false si no se pudo. */
    fun respaldar(datos: Datos, version: String, hoy: LocalDate = LocalDate.now()): Boolean {
        val carpeta = prefs.getString(CARPETA, null)?.let(Uri::parse) ?: return false
        val contrasena = contrasena() ?: return false
        return try {
            val texto = Respaldo.cifrar(Json.aJson(datos, version), contrasena)
            val resolver = app.contentResolver
            val padre = DocumentsContract.buildDocumentUriUsingTree(carpeta, DocumentsContract.getTreeDocumentId(carpeta))
            val nombre = "$PREFIJO$hoy.json"
            // Si ya hay uno de hoy, se reemplaza.
            hijos(carpeta).filter { it.second == nombre }.forEach { DocumentsContract.deleteDocument(resolver, it.first) }
            val nuevo = DocumentsContract.createDocument(resolver, padre, "application/json", nombre) ?: return false
            resolver.openOutputStream(nuevo, "wt")!!.use { it.write(texto.toByteArray(Charsets.UTF_8)) }
            hijos(carpeta).filter { it.second.startsWith(PREFIJO) }.sortedByDescending { it.second }.drop(CONSERVAR)
                .forEach { runCatching { DocumentsContract.deleteDocument(resolver, it.first) } }
            prefs.edit().putString(ULTIMO, hoy.toString()).apply()
            true
        } catch (e: Exception) {
            false
        } finally {
            contrasena.fill(' ')
        }
    }

    /** Archivos de la carpeta: (uri, nombre). */
    private fun hijos(arbol: Uri): List<Pair<Uri, String>> {
        val lista = DocumentsContract.buildChildDocumentsUriUsingTree(arbol, DocumentsContract.getTreeDocumentId(arbol))
        val columnas = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val r = mutableListOf<Pair<Uri, String>>()
        app.contentResolver.query(lista, columnas, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                r += DocumentsContract.buildDocumentUriUsingTree(arbol, c.getString(0)) to (c.getString(1) ?: "")
            }
        }
        return r
    }

    private fun nombreCarpeta(arbol: Uri): String =
        runCatching { DocumentsContract.getTreeDocumentId(arbol).substringAfterLast(':').ifEmpty { "Carpeta elegida" } }
            .getOrDefault("Carpeta elegida")

    private fun contrasena(): CharArray? = try {
        val bytes = archivoClave.readBytes()
        val cifrador = Cipher.getInstance("AES/GCM/NoPadding")
        cifrador.init(Cipher.DECRYPT_MODE, clave(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        val plano = cifrador.doFinal(bytes, 12, bytes.size - 12)
        String(plano, Charsets.UTF_8).toCharArray().also { plano.fill(0) }
    } catch (e: Exception) {
        null
    }

    private fun clave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    companion object {
        const val CADA_DIAS = 7L
        const val CONSERVAR = 4
        const val PREFIJO = "Eirmena-auto-"
        private const val ALIAS = "eirmena-respaldo-auto"
        private const val CARPETA = "carpeta"
        private const val ULTIMO = "ultimo"
    }
}
