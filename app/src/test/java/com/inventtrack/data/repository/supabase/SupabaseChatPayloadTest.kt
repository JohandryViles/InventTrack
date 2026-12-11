package com.inventtrack.data.repository.supabase

import com.inventtrack.data.chat.RuleBasedChatEngine
import com.inventtrack.data.model.ChatMessage
import com.inventtrack.data.repository.ChatRepository
import com.inventtrack.data.repository.fake.FakeAuthRepository
import com.inventtrack.data.repository.fake.FakeMovementRepository
import com.inventtrack.data.repository.fake.FakeProductRepository
import com.inventtrack.data.source.MockDataSource
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun edgeFunctionFalla_delegaEnDirectAiFallbackConHistorial() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val mock = MockDataSource()
        val products = FakeProductRepository(mock.productos(), dispatcher)
        val auth = FakeAuthRepository(listOf(mock.cuentaDemo()), dispatcher)
        val movements = FakeMovementRepository(mock.movimientos(), products, auth, dispatcher)
        val ruleFallback = RuleBasedChatEngine(products, movements)

        var preguntaRecibida = ""
        var historialRecibido = emptyList<ChatMessage>()
        val directAi = object : ChatRepository {
            override suspend fun ask(pregunta: String, historial: List<ChatMessage>): String {
                preguntaRecibida = pregunta
                historialRecibido = historial
                return "Respuesta directa de Gemini"
            }
        }
        val repo = SupabaseChatRepository(
            invokeEdgeFunction = { error("401 Invalid JWT") },
            fallback = ruleFallback,
            ioDispatcher = dispatcher,
            directAiFallback = directAi
        )
        val historial = listOf(ChatMessage("Hola", isUser = true))

        val respuesta = repo.ask("¿Qué debo reponer?", historial)

        assertEquals("Respuesta directa de Gemini", respuesta)
        assertEquals("¿Qué debo reponer?", preguntaRecibida)
        assertEquals(historial, historialRecibido)
    }

    @Test
    fun edgeFunctionFallaSinDirectAi_usaRuleBasedChatEngine() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val mock = MockDataSource()
        val products = FakeProductRepository(mock.productos(), dispatcher)
        val auth = FakeAuthRepository(listOf(mock.cuentaDemo()), dispatcher)
        val movements = FakeMovementRepository(mock.movimientos(), products, auth, dispatcher)
        val ruleFallback = RuleBasedChatEngine(products, movements)

        val repo = SupabaseChatRepository(
            invokeEdgeFunction = { null },
            fallback = ruleFallback,
            ioDispatcher = dispatcher,
            directAiFallback = null
        )

        val respuesta = repo.ask("¿Qué productos tienen stock bajo?", emptyList())

        assertTrue(respuesta.contains("stock bajo", ignoreCase = true))
    }
}
