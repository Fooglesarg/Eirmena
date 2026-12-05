package com.byfooglesframes.eirmena.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.byfooglesframes.eirmena.MainActivity
import com.byfooglesframes.eirmena.R
import com.byfooglesframes.eirmena.datos.Almacen
import com.byfooglesframes.eirmena.datos.Datos
import java.time.LocalDate
import java.time.ZoneId

/**
 * Widget de la pantalla de inicio. Se actualiza cuando cambian los datos, cuando suena un aviso y una vez
 * por día después de medianoche (con un despertador inexacto, que no gasta batería).
 */
class WidgetEirmena : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refrescarLeyendo(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == MEDIANOCHE) refrescarLeyendo(context)
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(medianoche(context))
    }

    private fun refrescarLeyendo(context: Context) {
        val pendiente = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                actualizar(app, Almacen(app).cargar())
            } catch (_: Exception) {
            } finally {
                pendiente.finish()
            }
        }.start()
    }

    companion object {
        private const val MEDIANOCHE = "com.byfooglesframes.eirmena.WIDGET_MEDIANOCHE"

        fun actualizar(context: Context, datos: Datos) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WidgetEirmena::class.java))
            if (ids.isEmpty()) return
            val t = TextosWidget.armar(datos)
            val abrir = PendingIntent.getActivity(
                context, 10, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val vistas = RemoteViews(context.packageName, R.layout.widget_eirmena).apply {
                setTextViewText(R.id.widget_arriba, t.arriba)
                setViewVisibility(R.id.widget_arriba, if (t.arriba.isEmpty()) View.GONE else View.VISIBLE)
                setTextViewText(R.id.widget_numero, t.numero)
                setTextViewText(R.id.widget_abajo, t.abajo)
                setViewVisibility(R.id.widget_abajo, if (t.abajo.isEmpty()) View.GONE else View.VISIBLE)
                setOnClickPendingIntent(R.id.widget_raiz, abrir)
            }
            manager.updateAppWidget(ids, vistas)
            programarMedianoche(context)
        }

        private fun programarMedianoche(context: Context) {
            val ms = LocalDate.now().plusDays(1).atTime(0, 1).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, ms, medianoche(context))
        }

        private fun medianoche(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 11, Intent(context, WidgetEirmena::class.java).setAction(MEDIANOCHE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
