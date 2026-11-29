package com.OYL.frutossecos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacionRegistroYAuthTest {

    private fun separarNombreYApellido(nombreCompleto: String): Pair<String, String> {
        val clean = nombreCompleto.trim()
        val partes = clean.split(" ", limit = 2)
        val primerNombre = partes[0]
        val apellido = if (partes.size > 1 && partes[1].trim().length >= 2) {
            partes[1].trim()
        } else {
            primerNombre
        }
        return primerNombre to apellido
    }

    private fun esCorreoValido(email: String): Boolean {
        val clean = email.trim()
        return clean.isNotBlank() && clean.contains("@") && clean.contains(".")
    }

    private fun normalizarIdentificadorLogin(aliasOEmail: String): String {
        val clean = aliasOEmail.trim()
        return when (clean.lowercase()) {
            "admin" -> "admin@oyl.cl"
            "cliente" -> "cliente@oyl.cl"
            else -> clean
        }
    }

    @Test
    fun separarNombreYApellido_conNombreSimple_cumpleMinimoDosCaracteres() {
        val (nombre, apellido) = separarNombreYApellido("Juape")
        assertEquals("Juape", nombre)
        assertEquals("Juape", apellido)
        assertTrue(apellido.length >= 2)
    }

    @Test
    fun separarNombreYApellido_conNombreYApellido_separaCorrectamente() {
        val (nombre, apellido) = separarNombreYApellido("Juan Perez")
        assertEquals("Juan", nombre)
        assertEquals("Perez", apellido)
    }

    @Test
    fun esCorreoValido_validaFormatoBasico() {
        assertTrue(esCorreoValido("cliente@oyl.cl"))
        assertFalse(esCorreoValido("sin_arroba.cl"))
        assertFalse(esCorreoValido("sin_punto@oyl"))
        assertFalse(esCorreoValido("   "))
    }

    @Test
    fun normalizarIdentificadorLogin_convierteAliasConocidosACorreo() {
        assertEquals("admin@oyl.cl", normalizarIdentificadorLogin("admin"))
        assertEquals("cliente@oyl.cl", normalizarIdentificadorLogin("Cliente"))
        assertEquals("juan@gmail.com", normalizarIdentificadorLogin("juan@gmail.com"))
    }
}
