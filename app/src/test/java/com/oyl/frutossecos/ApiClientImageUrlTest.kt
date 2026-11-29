package com.OYL.frutossecos

import com.OYL.frutossecos.data.remote.ApiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiClientImageUrlTest {

    @Test
    fun resolverUrlImagen_nulaOVacia_retornaImagenPorDefectoDelBackend() {
        val desdeNull = ApiClient.resolverUrlImagen(null)
        val desdeVacia = ApiClient.resolverUrlImagen("   ")

        assertTrue(desdeNull.startsWith("http://"))
        assertTrue(desdeNull.endsWith("/api/productos/imagenes/default.png"))
        assertEquals(desdeNull, desdeVacia)
    }

    @Test
    fun resolverUrlImagen_rutaRelativa_retornaUrlCompletaDelBackend() {
        val url = ApiClient.resolverUrlImagen("/api/productos/imagenes/almendras.png")

        assertTrue(url.startsWith("http://"))
        assertTrue(url.endsWith("/api/productos/imagenes/almendras.png"))
        assertTrue(!url.contains("//api/"))
    }

    @Test
    fun resolverUrlImagen_soloNombreArchivo_retornaUrlDelBackend() {
        val url = ApiClient.resolverUrlImagen("pistachos.png")

        assertTrue(url.startsWith("http://"))
        assertTrue(url.endsWith("/api/productos/imagenes/pistachos.png"))
    }

    @Test
    fun resolverUrlImagen_urlCompleta_seMantieneIntacta() {
        val original = "http://10.155.224.35:8080/api/productos/imagenes/chia.png"
        assertEquals(original, ApiClient.resolverUrlImagen(original))
    }
}
