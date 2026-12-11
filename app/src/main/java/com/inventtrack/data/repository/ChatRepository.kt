package com.inventtrack.data.repository

import com.inventtrack.data.model.ChatMessage

interface ChatRepository {
    /** Respuesta de InvenBot a [pregunta], usando opcionalmente el [historial] de conversación. */
    suspend fun ask(pregunta: String, historial: List<ChatMessage> = emptyList()): String
}
