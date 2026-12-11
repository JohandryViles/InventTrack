package com.inventtrack.data.remote

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import javax.net.ssl.SSLHandshakeException

class RemoteErrorsTest {

    private val mensajes = MensajesError("Error genérico.")

    @Test
    fun `UnknownHostException sin internet muestra mensaje de sin conexion`() {
        val error = UnknownHostException("Unable to resolve host")
        val mensaje = error.mensajeUsuario(mensajes, tieneInternet = { false })
        assertEquals(MENSAJE_SIN_CONEXION, mensaje)
    }

    @Test
    fun `UnknownHostException con internet validado indica servidor Supabase no disponible`() {
        val error = UnknownHostException("Unable to resolve host example.supabase.co")
        val mensaje = error.mensajeUsuario(mensajes, tieneInternet = { true })
        assertEquals(MENSAJE_SERVIDOR_NO_DISPONIBLE, mensaje)
    }

    @Test
    fun `UnresolvedAddressException envuelta en IOException con internet indica servidor no disponible`() {
        val error = IOException("Host unreachable", UnresolvedAddressException())
        val mensaje = error.mensajeUsuario(mensajes, tieneInternet = { true })
        assertEquals(MENSAJE_SERVIDOR_NO_DISPONIBLE, mensaje)
    }

    @Test
    fun `IOException con mensaje Unable to resolve host sin cause y con internet indica servidor no disponible`() {
        val error = IOException(
            """HTTP request to https://example.supabase.co/auth/v1/token (POST) failed with message: Unable to resolve host "example.supabase.co": No address associated with hostname"""
        )
        val mensaje = error.mensajeUsuario(mensajes, tieneInternet = { true })
        assertEquals(MENSAJE_SERVIDOR_NO_DISPONIBLE, mensaje)
    }

    @Test
    fun `IOException con mensaje Unable to resolve host sin internet muestra sin conexion`() {
        val error = IOException("""Unable to resolve host "example.supabase.co": No address associated with hostname""")
        val mensaje = error.mensajeUsuario(mensajes, tieneInternet = { false })
        assertEquals(MENSAJE_SIN_CONEXION, mensaje)
    }

    @Test
    fun `SocketTimeoutException muestra mensaje de tiempo agotado`() {
        val error = SocketTimeoutException("timeout")
        val mensaje = error.mensajeUsuario(mensajes, tieneInternet = { true })
        assertEquals(MENSAJE_TIEMPO_AGOTADO, mensaje)
    }

    @Test
    fun `SSLException muestra mensaje de error SSL`() {
        val error = SSLHandshakeException("Certificate error")
        val mensaje = error.mensajeUsuario(mensajes, tieneInternet = { true })
        assertEquals(MENSAJE_ERROR_SSL, mensaje)
    }

    @Test
    fun `IOException generica muestra mensaje de sin conexion`() {
        val error = IOException("Connection reset")
        val mensaje = error.mensajeUsuario(mensajes, tieneInternet = { true })
        assertEquals(MENSAJE_SIN_CONEXION, mensaje)
    }

    @Test
    fun `RemoteDataException conserva su propio mensaje`() {
        val error = RemoteDataException("Mensaje personalizado")
        val mensaje = error.mensajeUsuario(mensajes)
        assertEquals("Mensaje personalizado", mensaje)
    }

    @Test
    fun `runRemote convierte IOException en Result failure con RemoteDataException`() = runTest {
        val result = runRemote<Unit>("Fallo por defecto") {
            throw SocketTimeoutException("read timed out")
        }
        assertTrue(result.isFailure)
        val exception = result.exceptionOrNull()
        assertTrue(exception is RemoteDataException)
        assertEquals(MENSAJE_TIEMPO_AGOTADO, exception?.message)
    }
}
