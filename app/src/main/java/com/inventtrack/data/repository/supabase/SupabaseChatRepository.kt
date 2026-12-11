package com.inventtrack.data.repository.supabase

import android.util.Log
import com.inventtrack.data.chat.RuleBasedChatEngine
import com.inventtrack.data.model.ChatMessage
import com.inventtrack.data.remote.SupabaseClientProvider
import com.inventtrack.data.repository.ChatRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private const val TAG = "InventTrackChat"
private const val MAX_HISTORIAL = 10
private const val EDGE_FUNCTION_TIMEOUT_MS = 8_000L

/** Construye el cuerpo JSON para la Edge Function invenbot con los últimos turnos de la charla. */
internal fun construirPayloadChat(pregunta: String, historial: List<ChatMessage>): JsonObject =
    buildJsonObject {
        put("pregunta", pregunta.trim())
        val turnos = historial
            .filter { it.text.isNotBlank() }
            .takeLast(MAX_HISTORIAL)
            .dropWhile { !it.isUser }
        if (turnos.isNotEmpty()) {
            putJsonArray("historial") {
                turnos.forEach { msg ->
                    addJsonObject {
                        put("rol", if (msg.isUser) "user" else "model")
                        put("texto", msg.text.trim())
                    }
                }
            }
        }
    }

/**
 * InvenBot con IA: intenta primero la Edge Function `invenbot` de Supabase.
 * Si no está disponible o falla, usa [directAiFallback] (Gemini directo, si hay clave configurada)
 * y, como último respaldo sin red, [RuleBasedChatEngine].
 */
class SupabaseChatRepository internal constructor(
    private val invokeEdgeFunction: suspend (JsonObject) -> String?,
    private val fallback: RuleBasedChatEngine,
    private val ioDispatcher: CoroutineDispatcher,
    private val directAiFallback: ChatRepository? = null
) : ChatRepository {

    constructor(
        supabase: SupabaseClient,
        fallback: RuleBasedChatEngine,
        ioDispatcher: CoroutineDispatcher,
        directAiFallback: ChatRepository? = null
    ) : this(
        invokeEdgeFunction = { payload ->
            val response = supabase.functions.invoke(
                function = "invenbot",
                body = payload
            )
            SupabaseClientProvider.json.parseToJsonElement(response.bodyAsText())
                .jsonObject["respuesta"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
        },
        fallback = fallback,
        ioDispatcher = ioDispatcher,
        directAiFallback = directAiFallback
    )

    override suspend fun ask(pregunta: String, historial: List<ChatMessage>): String = withContext(ioDispatcher) {
        try {
            val payload = construirPayloadChat(pregunta, historial)
            val respuesta = withTimeoutOrNull(EDGE_FUNCTION_TIMEOUT_MS) {
                invokeEdgeFunction(payload)
            }
            respuesta ?: responderConRespaldo(pregunta, historial)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Edge Function invenbot falló; usando respaldo (${e.message})", e) }
            responderConRespaldo(pregunta, historial)
        }
    }

    private suspend fun responderConRespaldo(pregunta: String, historial: List<ChatMessage>): String =
        directAiFallback?.ask(pregunta, historial) ?: fallback.responder(pregunta)
}
