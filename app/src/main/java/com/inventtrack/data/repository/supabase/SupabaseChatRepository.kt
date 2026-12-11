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
 * InvenBot con IA: llama a la Edge Function invenbot (la clave de Gemini vive allí).
 * Si no hay red o la función falla, responde con [RuleBasedChatEngine].
 */
class SupabaseChatRepository(
    private val supabase: SupabaseClient,
    private val fallback: RuleBasedChatEngine,
    private val ioDispatcher: CoroutineDispatcher
) : ChatRepository {

    override suspend fun ask(pregunta: String, historial: List<ChatMessage>): String = withContext(ioDispatcher) {
        try {
            val response = supabase.functions.invoke(
                function = "invenbot",
                body = construirPayloadChat(pregunta, historial)
            )
            SupabaseClientProvider.json.parseToJsonElement(response.bodyAsText())
                .jsonObject["respuesta"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: fallback.responder(pregunta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Edge Function invenbot falló; usando respaldo local (${e.message})", e) }
            fallback.responder(pregunta)
        }
    }
}
