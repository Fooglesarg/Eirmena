package com.byfooglesframes.eirmena

import com.byfooglesframes.eirmena.avisos.Avisos
import com.byfooglesframes.eirmena.avisos.TipoAviso
import com.byfooglesframes.eirmena.datos.Ajustes
import com.byfooglesframes.eirmena.datos.Busqueda
import com.byfooglesframes.eirmena.datos.Contraccion
import com.byfooglesframes.eirmena.datos.Curiosidades
import com.byfooglesframes.eirmena.datos.Datos
import com.byfooglesframes.eirmena.datos.Embarazo
import com.byfooglesframes.eirmena.datos.EtapaVida
import com.byfooglesframes.eirmena.datos.Flujo
import com.byfooglesframes.eirmena.datos.ItemCompra
import com.byfooglesframes.eirmena.datos.Json
import com.byfooglesframes.eirmena.datos.Medicamento
import com.byfooglesframes.eirmena.datos.RegistroDia
import com.byfooglesframes.eirmena.datos.SesionMovimientos
import com.byfooglesframes.eirmena.datos.Sintoma
import com.byfooglesframes.eirmena.datos.TipoTurno
import com.byfooglesframes.eirmena.datos.Turno
import com.byfooglesframes.eirmena.datos.ZonaDolor
import com.byfooglesframes.eirmena.educacion.Alertas
import com.byfooglesframes.eirmena.educacion.Contadores
import com.byfooglesframes.eirmena.educacion.Informes
import com.byfooglesframes.eirmena.educacion.OpcionesInforme
import com.byfooglesframes.eirmena.widget.TextosWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class NovedadesTest {
    private val d1 = LocalDate.parse("2026-11-01")

    private fun conPeriodo(ajustes: Ajustes = Ajustes(bienvenidaHecha = true)): Datos {
        var r = Datos(ajustes)
        for (k in 0 until 5) r = r.conDia(RegistroDia(d1.plusDays(k.toLong()), Flujo.MEDIO))
        return r
    }

    @Test fun todoLoNuevoViajaEnElRespaldo() {
        val t = LocalDateTime.parse("2026-11-20T10:00")
        val d = Datos(
            Ajustes(corona = LocalDate.parse("2026-12-03"), widgetDiscreto = false),
            mapOf(d1 to RegistroDia(d1, dolor = 7, zonasDolor = setOf(ZonaDolor.VIENTRE), medicamentos = setOf(Medicamento.IBUPROFENO),
                peso = 61.5, presionAlta = 118, presionBaja = 76, horasSueno = 6.5, sofocos = 4)),
            turnos = listOf(Turno("a", d1.plusDays(3), LocalTime.of(9, 30), TipoTurno.PAP, "Hospital", false)),
            contracciones = listOf(Contraccion(t, t.plusSeconds(50)), Contraccion(t.plusMinutes(6))),
            movimientos = listOf(SesionMovimientos(t, 10, t.plusMinutes(25))),
            compras = listOf(ItemCompra("Toallitas"), ItemCompra("Copa", falta = false)),
        )
        assertEquals(d, Json.desdeJson(Json.aJson(d)))
    }

    @Test fun losRespaldosViejosSiguenAbriendo() {
        val viejo = """{"app":"Eirmena","formato":1,"ajustes":{},"dias":[{"fecha":"2026-11-01","flujo":"MEDIO"}]}"""
        val d = Json.desdeJson(viejo)
        assertTrue(d.turnos.isEmpty() && d.compras.isEmpty())
        assertTrue(d.ajustes.widgetDiscreto)
        assertNull(d.dia(d1).dolor)
    }

    @Test fun avisoDeTurnoElDiaAntesYElMismoDia() {
        val turno = Turno("x", d1.plusDays(10), LocalTime.of(15, 0), TipoTurno.ECOGRAFIA)
        val d = conPeriodo().copy(turnos = listOf(turno))
        val ev = Avisos.eventos(d, d1.plusDays(5).atStartOfDay(), d1.plusDays(12).atStartOfDay()).filter { it.tipo == TipoAviso.TURNO }
        assertEquals(listOf(d1.plusDays(9).atTime(19, 0), d1.plusDays(10).atTime(13, 0)), ev.map { it.momento })
        // Un turno ya hecho no avisa.
        val hecho = d.copy(turnos = listOf(turno.copy(hecho = true)))
        assertTrue(Avisos.eventos(hecho, d1.plusDays(5).atStartOfDay(), d1.plusDays(12).atStartOfDay()).none { it.tipo == TipoAviso.TURNO })
    }

    @Test fun avisoDeComprasSoloSiFaltaAlgo() {
        val d = conPeriodo().copy(compras = listOf(ItemCompra("Toallitas")))
        val ev = Avisos.eventos(d, d1.plusDays(5).atStartOfDay(), d1.plusDays(30).atStartOfDay()).filter { it.tipo == TipoAviso.COMPRAS }
        // Ciclo de 28 días: el próximo período el 29/11, aviso 3 días antes.
        assertEquals(listOf(LocalDate.parse("2026-11-26").atTime(19, 0)), ev.map { it.momento })
        val nadaFalta = d.copy(compras = listOf(ItemCompra("Toallitas", falta = false)))
        assertTrue(Avisos.eventos(nadaFalta, d1.plusDays(5).atStartOfDay(), d1.plusDays(30).atStartOfDay()).none { it.tipo == TipoAviso.COMPRAS })
    }

    @Test fun widgetDiscretoNoDiceNadaDelCiclo() {
        val hoy = d1.plusDays(10)
        val discreto = TextosWidget.armar(conPeriodo(), hoy)
        assertEquals("18", discreto.numero)
        assertEquals("días", discreto.abajo)
        assertEquals("", discreto.arriba)
        val completo = TextosWidget.armar(conPeriodo(Ajustes(bienvenidaHecha = true, widgetDiscreto = false)), hoy)
        assertTrue(completo.abajo.contains("período"))
        val embarazo = Ajustes(bienvenidaHecha = true, etapa = EtapaVida.EMBARAZO, embarazo = Embarazo(d1.minusWeeks(20)))
        assertEquals("20", TextosWidget.armar(Datos(embarazo), d1).numero)
    }

    @Test fun buscaSinTildesEnNotasYEtiquetas() {
        val d = Datos(dias = mapOf(
            d1 to RegistroDia(d1, nota = "Migraña después del viaje"),
            d1.plusDays(1) to RegistroDia(d1.plusDays(1), sintomas = setOf(Sintoma.COLICOS), medicamentos = setOf(Medicamento.IBUPROFENO)),
        ))
        assertEquals(listOf(d1), Busqueda.buscar(d, "migrana").map { it.fecha })
        assertEquals(listOf(d1.plusDays(1)), Busqueda.buscar(d, "colicos").map { it.fecha })
        assertEquals(listOf(d1.plusDays(1)), Busqueda.buscar(d, "IBUPRO").map { it.fecha })
        assertTrue(Busqueda.buscar(d, "x").isEmpty())
    }

    @Test fun alertaDeDolorFuerte() {
        var d = Datos(Ajustes(bienvenidaHecha = true))
        for (c in 0 until 3) for (k in 0 until 5) {
            val f = d1.plusDays(c * 28L + k)
            d = d.conDia(RegistroDia(f, Flujo.MEDIO, dolor = if (k == 0 && c < 2) 8 else null))
        }
        val ids = Alertas.calcular(d, d1.plusDays(70)).map { it.id }
        assertTrue(ids.toString(), "dolor-fuerte" in ids)
    }

    @Test fun presionAltaEnElEmbarazoAvisaConUnaSola() {
        val hoy = d1.plusDays(100)
        val a = Ajustes(bienvenidaHecha = true, etapa = EtapaVida.EMBARAZO, embarazo = Embarazo(d1))
        val d = Datos(a, mapOf(hoy.minusDays(1) to RegistroDia(hoy.minusDays(1), presionAlta = 145, presionBaja = 92)))
        val alertas = Alertas.calcular(d, hoy)
        assertEquals(1, alertas.size)
        assertTrue(alertas[0].id.startsWith("presion-embarazo"))
        // Fuera del embarazo hacen falta dos mediciones.
        assertTrue(Alertas.calcular(d.copy(ajustes = Ajustes(bienvenidaHecha = true)), hoy).none { it.id == "presion-alta" })
    }

    @Test fun informeIncluyeDolorYCuerpo() {
        var d = conPeriodo()
        d = d.conDia(d.dia(d1).copy(dolor = 6, medicamentos = setOf(Medicamento.IBUPROFENO)))
        d = d.conDia(RegistroDia(d1.plusDays(10), peso = 60.0, presionAlta = 120, presionBaja = 80))
        val md = Informes.markdown(Informes.armar(d, OpcionesInforme(), d1.plusDays(20)))
        assertTrue(md.contains("## Dolor"))
        assertTrue(md.contains("6/10"))
        assertTrue(md.contains("## Cuerpo y sueño"))
        assertTrue(md.contains("120/80"))
    }

    @Test fun reglaCincoUnoUno() {
        val ahora = LocalDateTime.parse("2026-11-20T12:00")
        val cada4 = (0 until 15).map { i ->
            val ini = ahora.minusMinutes(60).plusMinutes(i * 4L)
            Contraccion(ini, ini.plusSeconds(65))
        }
        val r = Contadores.resumen(cada4, ahora)
        assertTrue(r.regla511)
        assertEquals(240L, r.intervaloPromedio)
        assertFalse(Contadores.resumen(cada4.takeLast(5), ahora).regla511)
        assertEquals("1 min 05 s", Contadores.texto(65))
    }

    @Test fun laCoronaSeAbreDespuesDelTrofeo() {
        repeat(50) { assertFalse(Curiosidades.esEstrella(Curiosidades.sortear(null)!!.id)) }
        repeat(50) { assertTrue(Curiosidades.esEstrella(Curiosidades.sortear(null, trofeo = true)!!.id)) }
        assertNull(Curiosidades.sortear(null, trofeo = true, corona = true))
        assertEquals(12, Curiosidades.estrellas.size)
        val ids = (Curiosidades.todas + Curiosidades.estrellas).map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(Curiosidades.estrellasCompletas(Curiosidades.estrellas.map { it.id }))
    }
}
