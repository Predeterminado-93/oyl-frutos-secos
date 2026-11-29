package com.OYL.frutossecos

import com.OYL.frutossecos.data.local.entities.ProductoEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogoFiltroTest {

    private val catalogo = listOf(
        ProductoEntity(
            id = 1,
            nombre = "Almendras crudas",
            descripcion = "Sin sal",
            fotoUrl = "/api/productos/imagenes/almendras.png",
            precio = 1200.0,
            stock = 50,
            categoria = "Frutos secos",
            activo = true
        ),
        ProductoEntity(
            id = 2,
            nombre = "Semillas de chía",
            descripcion = "Orgánicas",
            fotoUrl = "/api/productos/imagenes/chia.png",
            precio = 900.0,
            stock = 80,
            categoria = "Semillas",
            activo = true
        ),
        ProductoEntity(
            id = 3,
            nombre = "Mango deshidratado",
            descripcion = "Sin azúcar",
            fotoUrl = "/api/productos/imagenes/mango.png",
            precio = 1100.0,
            stock = 0,
            categoria = "Deshidratados",
            activo = false
        )
    )

    private fun filtrar(categoria: String, busqueda: String): List<ProductoEntity> {
        return catalogo
            .filter { it.activo }
            .filter { categoria == "Todos" || it.categoria.equals(categoria, ignoreCase = true) }
            .filter { busqueda.isBlank() || it.nombre.contains(busqueda.trim(), ignoreCase = true) }
    }

    @Test
    fun filtrar_todos_excluyeInactivos() {
        val resultado = filtrar(categoria = "Todos", busqueda = "")
        assertEquals(2, resultado.size)
        assertEquals(listOf("Almendras crudas", "Semillas de chía"), resultado.map { it.nombre })
    }

    @Test
    fun filtrar_porCategoriaYBusqueda_retornaCoincidenciasExactas() {
        val porCategoria = filtrar(categoria = "Semillas", busqueda = "")
        assertEquals(1, porCategoria.size)
        assertEquals("Semillas de chía", porCategoria.first().nombre)

        val porBusqueda = filtrar(categoria = "Todos", busqueda = "almendra")
        assertEquals(1, porBusqueda.size)
        assertEquals("Almendras crudas", porBusqueda.first().nombre)
    }
}
