package com.inventtrack.data.chat

import com.inventtrack.data.model.ChatMessage
import com.inventtrack.data.model.Lote
import com.inventtrack.data.model.Movimiento
import com.inventtrack.data.model.Producto
import com.inventtrack.data.model.TipoMovimiento
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class GeminiChatRepositoryTest {

    @Test
    fun construirResumenInventarioJson_incluyeStockBajoLotesYSalidas30Dias() {
        val hoy = LocalDate.of(2026, 12, 10)
        val productos = listOf(
            Producto(id = 1, nombre = "Paracetamol 500mg", categoria = "Analgésicos", descripcion = "Tabletas", precio = 3.5, stockActual = 8, stockMinimo = 15),
            Producto(id = 2, nombre = "Ibuprofeno 400mg", categoria = "Analgésicos", descripcion = "Cápsulas", precio = 4.0, stockActual = 50, stockMinimo = 10)
        )
        val movimientos = listOf(
            Movimiento(1, 1, "Paracetamol 500mg", TipoMovimiento.SALIDA, 12, LocalDateTime.of(2026, 12, 10, 9, 0), "Ana"),
            Movimiento(2, 1, "Paracetamol 500mg", TipoMovimiento.ENTRADA, 20, LocalDateTime.of(2026, 12, 1, 9, 0), "Ana")
        )
        val lotes = listOf(
            Lote("L1", 1, "LOT-2026-A", LocalDate.of(2026, 12, 25), 8)
        )

        val json = construirResumenInventarioJson(productos, movimientos, lotes, hoy)

        assertTrue(json.contains("Paracetamol 500mg"))
        assertTrue(json.contains("\"salidas_30_dias\":12"))
        assertTrue(json.contains("\"entradas_30_dias\":20"))
        assertTrue(json.contains("LOT-2026-A"))
    }

    @Test
    fun construirRequestGemini_alternaRolesYDescartaSaludoInicial() {
        val historial = listOf(
            ChatMessage("¡Hola! Soy InvenBot.", isUser = false),
            ChatMessage("cuanto parasetamol ay", isUser = true),
            ChatMessage("Quedan 8 unidades de Paracetamol 500mg.", isUser = false)
        )

        val request = construirRequestGemini("debo reponerlo?", historial, """{"productos":[]}""")
        val contents = request["contents"]!!.jsonArray

        assertEquals(3, contents.size)
        assertEquals("user", contents[0].jsonObject["role"]?.jsonPrimitive?.content)
        assertEquals("model", contents[1].jsonObject["role"]?.jsonPrimitive?.content)
        assertEquals("user", contents[2].jsonObject["role"]?.jsonPrimitive?.content)
        assertEquals(
            "debo reponerlo?",
            contents[2].jsonObject["parts"]!!.jsonArray[0].jsonObject["text"]?.jsonPrimitive?.content
        )
    }

    @Test
    fun extraerRespuestaGemini_devuelveTextoDelPrimerCandidato() {
        val raw = """
            {
              "candidates": [
                {
                  "finishReason": "STOP",
                  "content": {
                    "role": "model",
                    "parts": [
                      { "text": "Te recomiendo reponer Paracetamol 500mg." }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        assertEquals("Te recomiendo reponer Paracetamol 500mg.", extraerRespuestaGemini(raw))
    }

    @Test
    fun extraerRespuestaGemini_sinCandidatosDevuelveNull() {
        assertNull(extraerRespuestaGemini("""{"candidates":[]}"""))
    }
}
