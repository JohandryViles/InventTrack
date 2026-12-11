package com.inventtrack.data.repository.supabase

import com.inventtrack.data.model.ChatMessage
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SupabaseChatPayloadTest {

    @Test
    fun sinHistorial_omiteCampoHistorialYRecortaPregunta() {
        val payload = construirPayloadChat("  ¿Qué debo reponer?  ", emptyList())

        assertEquals("¿Qué debo reponer?", payload["pregunta"]?.jsonPrimitive?.content)
        assertNull(payload["historial"])
    }

    @Test
    fun conHistorial_mapeaRolesYDescartaSaludoInicialDelBot() {
        val historial = listOf(
            ChatMessage("Hola, soy InvenBot", isUser = false),
            ChatMessage("Stock de parasetamol", isUser = true),
            ChatMessage("Tienes 60 unidades de Paracetamol 500mg.", isUser = false)
        )

        val payload = construirPayloadChat("¿Y cuánto cuesta?", historial)
        val turnos = payload["historial"]!!.jsonArray

        assertEquals(2, turnos.size)
        assertEquals("user", turnos[0].jsonObject["rol"]?.jsonPrimitive?.content)
        assertEquals("Stock de parasetamol", turnos[0].jsonObject["texto"]?.jsonPrimitive?.content)
        assertEquals("model", turnos[1].jsonObject["rol"]?.jsonPrimitive?.content)
        assertEquals("Tienes 60 unidades de Paracetamol 500mg.", turnos[1].jsonObject["texto"]?.jsonPrimitive?.content)
    }

    @Test
    fun conHistorialLargo_conservaSoloLosUltimosDiezTurnos() {
        val historial = (1..14).map { idx ->
            ChatMessage("Mensaje $idx", isUser = idx % 2 == 1)
        }

        val payload = construirPayloadChat("Última pregunta", historial)
        val turnos = payload["historial"]!!.jsonArray

        assertEquals(10, turnos.size)
        assertEquals("Mensaje 5", turnos.first().jsonObject["texto"]?.jsonPrimitive?.content)
        assertEquals("Mensaje 14", turnos.last().jsonObject["texto"]?.jsonPrimitive?.content)
    }
}
