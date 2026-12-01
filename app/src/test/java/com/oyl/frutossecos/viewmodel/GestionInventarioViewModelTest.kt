package com.OYL.frutossecos.viewmodel

import android.app.Application
import androidx.room.withTransaction
import com.OYL.frutossecos.data.local.dao.MovimientoInventarioDao
import com.OYL.frutossecos.data.local.dao.NotificacionDao
import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.dao.UsuarioDao
import com.OYL.frutossecos.data.local.db.AppDatabase
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.ui.screens.gestioninventario.GestionInventarioViewModel
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GestionInventarioViewModelTest {

    // --- Preparar ---
    private val application     = mockk<Application>(relaxed = true)
    private val db              = mockk<AppDatabase>(relaxed = true)
    private val productoDao     = mockk<ProductoDao>(relaxed = true)
    private val movimientoDao   = mockk<MovimientoInventarioDao>(relaxed = true)
    private val notificacionDao = mockk<NotificacionDao>(relaxed = true)
    private val usuarioDao      = mockk<UsuarioDao>(relaxed = true)

    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())
        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { db.withTransaction(any<suspend () -> Any?>()) } coAnswers {
            val block = secondArg<suspend () -> Any?>()
            block.invoke()
        }
        every { productoDao.todos() } returns flowOf(emptyList())
        every { movimientoDao.todos() } returns flowOf(emptyList())
    }

    @After
    fun restaurarCorrutinas() {
        unmockkStatic("androidx.room.RoomDatabaseKt")
        Dispatchers.resetMain()
    }

    private fun crearViewModel() = GestionInventarioViewModel(
        application, db, productoDao, movimientoDao, notificacionDao, usuarioDao
    )

    // --- Pruebas ---

    @Test
    fun `cambiarBusqueda actualizaTexto`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarBusqueda("almendra")

        // Verificar
        vm.uiState.value.busqueda shouldBe "almendra"
    }

    @Test
    fun `cambiarTipo entrada actualizaTipo`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarTipo("ENTRADA")

        // Verificar
        vm.uiState.value.tipoMovimiento shouldBe "ENTRADA"
    }

    @Test
    fun `cambiarTipo tipoInvalido noModificaEstado`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        val tipoOriginal = vm.uiState.value.tipoMovimiento

        // Actuar
        vm.cambiarTipo("INVALIDO")

        // Verificar
        vm.uiState.value.tipoMovimiento shouldBe tipoOriginal
    }

    @Test
    fun `cambiarCantidad soloAceptaDigitos`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarCantidad("50")
        vm.uiState.value.cantidad shouldBe "50"

        vm.cambiarCantidad("abc")

        // Verificar — no debe cambiar con texto no numérico
        vm.uiState.value.cantidad shouldBe "50"
    }

    @Test
    fun `cambiarObservacion actualizaTexto`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarObservacion("Revisión de bodega")

        // Verificar
        vm.uiState.value.observacion shouldBe "Revisión de bodega"
    }

    @Test
    fun `seleccionarProducto limpiaCantidadYErrores`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        val producto = ProductoEntity(
            id = 1, nombre = "Nueces", descripcion = "", fotoUrl = "",
            precio = 1800.0, stock = 30, categoria = "Frutos secos", activo = true
        )

        // Actuar
        vm.seleccionarProducto(producto)

        // Verificar
        vm.uiState.value.productoSeleccionado shouldBe producto
        vm.uiState.value.cantidad shouldBe ""
        vm.uiState.value.error shouldBe null
    }

    @Test
    fun `limpiarMensaje borraMensajeYError`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.limpiarMensaje()

        // Verificar
        vm.uiState.value.mensaje shouldBe null
        vm.uiState.value.error shouldBe null
    }

    @Test
    fun `registrarMovimiento sinProducto muestraError`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.registrarMovimiento()

        // Verificar
        vm.uiState.value.error shouldBe "Selecciona un producto."
    }

    @Test
    fun `registrarMovimiento conCantidadCero muestraError`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        val producto = ProductoEntity(
            id = 1, nombre = "Almendras", descripcion = "", fotoUrl = "",
            precio = 1200.0, stock = 50, categoria = "Frutos secos", activo = true
        )
        vm.seleccionarProducto(producto)
        vm.cambiarCantidad("0")

        // Actuar
        vm.registrarMovimiento()

        // Verificar
        vm.uiState.value.error shouldBe "Ingresa una cantidad mayor que cero."
    }

    @Test
    fun `registrarMovimiento entradaExitosa actualizaStockYRegistraMovimiento`() = runTest {
        // Preparar
        val producto = ProductoEntity(
            id = 1, nombre = "Almendras", descripcion = "", fotoUrl = "",
            precio = 1200.0, stock = 50, stockMinimo = 5, categoria = "Frutos secos", activo = true
        )
        coEvery { productoDao.obtenerPorId(1) } returns producto
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.seleccionarProducto(producto)
        vm.cambiarTipo("ENTRADA")
        vm.cambiarCantidad("20")
        vm.cambiarObservacion("  Compra proveedor  ")

        // Actuar
        vm.registrarMovimiento()
        advanceUntilIdle()

        // Verificar
        coVerify(exactly = 1) { productoDao.actualizarStock(1, 70) }
        coVerify(exactly = 1) {
            movimientoDao.insertar(match {
                it.productoId == 1 && it.tipo == "ENTRADA" &&
                    it.cantidad == 20 && it.stockAnterior == 50 && it.stockNuevo == 70 &&
                    it.observacion == "Compra proveedor"
            })
        }
        vm.uiState.value.guardando shouldBe false
        vm.uiState.value.cantidad shouldBe ""
        vm.uiState.value.observacion shouldBe ""
        vm.uiState.value.mensaje shouldBe "Movimiento registrado correctamente."
    }

    @Test
    fun `registrarMovimiento salidaConStockBajo notificaAlAdministrador`() = runTest {
        // Preparar
        val producto = ProductoEntity(
            id = 2, nombre = "Nueces", descripcion = "", fotoUrl = "",
            precio = 1800.0, stock = 10, stockMinimo = 5, categoria = "Frutos secos", activo = true
        )
        val admin = UsuarioEntity(
            id = 99, nombre = "Admin", alias = "admin", email = "admin@oyl.cl",
            password = "123", telefono = "123", direccion = "Tienda", rol = "ADMIN", sesionActiva = true
        )
        coEvery { productoDao.obtenerPorId(2) } returns producto
        coEvery { usuarioDao.obtenerPorAlias("admin") } returns admin

        val vm = crearViewModel()
        advanceUntilIdle()
        vm.seleccionarProducto(producto)
        vm.cambiarTipo("SALIDA")
        vm.cambiarCantidad("6")

        // Actuar
        vm.registrarMovimiento()
        advanceUntilIdle()

        // Verificar
        coVerify(exactly = 1) { productoDao.actualizarStock(2, 4) }
        coVerify(exactly = 1) {
            notificacionDao.insertar(match {
                it.usuarioId == 99 && it.tipo == "STOCK" && it.titulo == "Stock bajo"
            })
        }
        vm.uiState.value.mensaje shouldBe "Movimiento registrado correctamente."
    }

    @Test
    fun `registrarMovimiento salidaSinStockSuficiente muestraError`() = runTest {
        // Preparar
        val producto = ProductoEntity(
            id = 3, nombre = "Avellanas", descripcion = "", fotoUrl = "",
            precio = 1500.0, stock = 5, stockMinimo = 2, categoria = "Frutos secos", activo = true
        )
        coEvery { productoDao.obtenerPorId(3) } returns producto
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.seleccionarProducto(producto)
        vm.cambiarTipo("SALIDA")
        vm.cambiarCantidad("10")

        // Actuar
        vm.registrarMovimiento()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.guardando shouldBe false
        vm.uiState.value.error shouldBe "No hay stock suficiente para esa salida."
    }

    @Test
    fun `registrarMovimiento productoInexistente muestraError`() = runTest {
        // Preparar
        val producto = ProductoEntity(
            id = 4, nombre = "Pasas", descripcion = "", fotoUrl = "",
            precio = 900.0, stock = 10, stockMinimo = 2, categoria = "Frutos secos", activo = true
        )
        coEvery { productoDao.obtenerPorId(4) } returns null
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.seleccionarProducto(producto)
        vm.cambiarCantidad("5")

        // Actuar
        vm.registrarMovimiento()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.error shouldBe "El producto ya no existe."
    }

    @Test
    fun `registrarMovimiento cantidadExcedeMaximo muestraError`() = runTest {
        // Preparar
        val producto = ProductoEntity(
            id = 5, nombre = "Pistachos", descripcion = "", fotoUrl = "",
            precio = 2500.0, stock = Int.MAX_VALUE, stockMinimo = 2, categoria = "Frutos secos", activo = true
        )
        coEvery { productoDao.obtenerPorId(5) } returns producto
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.seleccionarProducto(producto)
        vm.cambiarTipo("ENTRADA")
        vm.cambiarCantidad("1")

        // Actuar
        vm.registrarMovimiento()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.error shouldBe "La cantidad excede el límite permitido."
    }
}
