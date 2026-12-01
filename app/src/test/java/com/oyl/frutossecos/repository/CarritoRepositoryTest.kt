package com.OYL.frutossecos.repository

import com.OYL.frutossecos.data.local.dao.CarritoDao
import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.entities.CarritoItemEntity
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.repository.CarritoRepository
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CarritoRepositoryTest {

    // --- Preparar ---
    private val carritoDao  = mockk<CarritoDao>(relaxed = true)
    private val productoDao = mockk<ProductoDao>(relaxed = true)
    private val repository  = CarritoRepository(carritoDao, productoDao)

    private val productoActivo = ProductoEntity(
        id = 10, nombre = "Almendras", descripcion = "Tostadas",
        fotoUrl = "", precio = 1500.0, stock = 20, categoria = "Frutos secos", activo = true
    )

    private val itemDePrueba = CarritoItemEntity(
        id = 1, usuarioId = 1, productoId = 10,
        productoNombre = "Almendras", productoFotoUrl = "",
        productoPrecio = 1500.0, productoCategoria = "Frutos secos",
        cantidad = 2
    )

    // --- Pruebas ---

    @Test
    fun `itemsPorUsuario retornaFlowDelDao`() = runTest {
        // Preparar
        every { carritoDao.itemsPorUsuario(1) } returns flowOf(listOf(itemDePrueba))

        // Actuar
        val items = repository.itemsPorUsuario(1).first()

        // Verificar
        items shouldBe listOf(itemDePrueba)
    }

    @Test
    fun `agregar conCantidadMenorAUno retornaFailure`() = runTest {
        // Preparar / Actuar
        val res = repository.agregar(usuarioId = 1, producto = productoActivo, cantidad = 0)

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `agregar productoSinStock retornaFailure`() = runTest {
        // Preparar
        val sinStock = productoActivo.copy(stock = 0)

        // Actuar
        val res = repository.agregar(usuarioId = 1, producto = sinStock, cantidad = 1)

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `agregar superandoStockDisponible retornaFailure`() = runTest {
        // Preparar
        coEvery { carritoDao.obtenerItem(1, 10) } returns itemDePrueba.copy(cantidad = 18)

        // Actuar
        val res = repository.agregar(usuarioId = 1, producto = productoActivo, cantidad = 5)

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `agregar itemExistente actualizaCantidadEnDao`() = runTest {
        // Preparar
        coEvery { carritoDao.obtenerItem(1, 10) } returns itemDePrueba.copy(cantidad = 2)

        // Actuar
        val res = repository.agregar(usuarioId = 1, producto = productoActivo, cantidad = 3)

        // Verificar
        res.isSuccess shouldBe true
        coVerify(exactly = 1) { carritoDao.actualizarCantidad(1, 5) }
    }

    @Test
    fun `agregar itemNuevo insertaEnDao`() = runTest {
        // Preparar
        coEvery { carritoDao.obtenerItem(1, 10) } returns null

        // Actuar
        val res = repository.agregar(usuarioId = 1, producto = productoActivo, cantidad = 2)

        // Verificar
        res.isSuccess shouldBe true
        coVerify(exactly = 1) { carritoDao.insertar(any()) }
    }

    @Test
    fun `cambiarCantidad menorAUno retornaFailure`() = runTest {
        // Preparar / Actuar
        val res = repository.cambiarCantidad(itemDePrueba, 0)

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `cambiarCantidad productoInactivo retornaFailure`() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(10) } returns productoActivo.copy(activo = false)

        // Actuar
        val res = repository.cambiarCantidad(itemDePrueba, 3)

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `cambiarCantidad superaStock retornaFailure`() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(10) } returns productoActivo.copy(stock = 4)

        // Actuar
        val res = repository.cambiarCantidad(itemDePrueba, 10)

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `cambiarCantidad valido actualizaCantidad`() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(10) } returns productoActivo

        // Actuar
        val res = repository.cambiarCantidad(itemDePrueba, 5)

        // Verificar
        res.isSuccess shouldBe true
        coVerify(exactly = 1) { carritoDao.actualizarCantidad(1, 5) }
    }

    @Test
    fun `eliminar llamaAlDao`() = runTest {
        // Preparar / Actuar
        repository.eliminar(itemDePrueba)

        // Verificar
        coVerify(exactly = 1) { carritoDao.eliminar(itemDePrueba) }
    }

    @Test
    fun `validarDisponibilidad todoDisponible retornaNull`() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(10) } returns productoActivo

        // Actuar
        val msg = repository.validarDisponibilidad(listOf(itemDePrueba))

        // Verificar
        msg shouldBe null
    }

    @Test
    fun `validarDisponibilidad productoInactivo retornaMensaje`() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(10) } returns null

        // Actuar
        val msg = repository.validarDisponibilidad(listOf(itemDePrueba))

        // Verificar
        msg shouldBe "Almendras ya no está disponible. Quítalo del carrito."
    }

    @Test
    fun `validarDisponibilidad stockInsuficiente retornaMensaje`() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(10) } returns productoActivo.copy(stock = 1)

        // Actuar
        val msg = repository.validarDisponibilidad(listOf(itemDePrueba))

        // Verificar
        msg shouldBe "Stock insuficiente de Almendras: hay 1 un. y tienes 2 en el carrito."
    }
}
