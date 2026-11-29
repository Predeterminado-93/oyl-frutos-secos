package com.OYL.frutossecos

import com.OYL.frutossecos.data.local.entities.CarritoItemEntity
import com.OYL.frutossecos.data.local.entities.PedidoEntity
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.repository.COSTO_DESPACHO
import com.OYL.frutossecos.data.repository.METODO_DESPACHO
import com.OYL.frutossecos.data.repository.METODO_RETIRO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntidadesYModelosTest {

    @Test
    fun carrito_calculoSubtotalYTotalConDespacho() {
        val items = listOf(
            CarritoItemEntity(
                usuarioId = 1,
                productoId = 10,
                productoNombre = "Almendras crudas",
                productoPrecio = 1200.0,
                productoFotoUrl = "/api/productos/imagenes/almendras.png",
                productoCategoria = "Frutos secos",
                cantidad = 2
            ),
            CarritoItemEntity(
                usuarioId = 1,
                productoId = 11,
                productoNombre = "Nueces peladas",
                productoPrecio = 1800.0,
                productoFotoUrl = "/api/productos/imagenes/nueces.png",
                productoCategoria = "Frutos secos",
                cantidad = 1
            )
        )

        val subtotal = items.sumOf { it.productoPrecio * it.cantidad }
        val totalRetiro = subtotal + if (METODO_RETIRO == METODO_DESPACHO) COSTO_DESPACHO else 0.0
        val totalDespacho = subtotal + COSTO_DESPACHO

        assertEquals(4200.0, subtotal, 0.01)
        assertEquals(4200.0, totalRetiro, 0.01)
        assertEquals(6200.0, totalDespacho, 0.01)
    }

    @Test
    fun producto_deteccionStockBajo() {
        val stockNormal = ProductoEntity(
            id = 1,
            nombre = "Almendras crudas",
            descripcion = "Naturales",
            fotoUrl = "/api/productos/imagenes/almendras.png",
            precio = 1200.0,
            stock = 20,
            categoria = "Frutos secos",
            stockMinimo = 5
        )
        val stockBajo = stockNormal.copy(id = 2, nombre = "Mango deshidratado", stock = 3)

        assertFalse(stockNormal.stock <= stockNormal.stockMinimo)
        assertTrue(stockBajo.stock <= stockBajo.stockMinimo)
    }

    @Test
    fun pedido_valoresPorDefectoCorrectos() {
        val pedido = PedidoEntity(
            usuarioId = 2,
            usuarioAlias = "cliente",
            estado = "PENDIENTE",
            total = 3000.0,
            itemsResumen = "2x Almendras crudas",
            puntoRetiroNombre = "Tienda Matriz OYL Frutos Secos"
        )

        assertEquals("PENDIENTE", pedido.estado)
        assertEquals(3000.0, pedido.total, 0.01)
        assertEquals(METODO_RETIRO, pedido.metodoEntrega)
    }
}
