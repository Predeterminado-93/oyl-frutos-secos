package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.CarritoRepository
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.detalle.DetalleViewModel
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetalleViewModelTest {

    private val application  = mockk<Application>(relaxed = true)
    private val usuarioRepo  = mockk<UsuarioRepository>(relaxed = true)
    private val carritoRepo  = mockk<CarritoRepository>(relaxed = true)
    private val productoDao  = mockk<ProductoDao>(relaxed = true)

    private val productoDePrueba = ProductoEntity(
        id = 5, nombre = "Pistachos", descripcion = "Tostados",
        fotoUrl = "", precio = 3000.0, stock = 10, categoria = "Frutos secos", activo = true
    )

    private fun crearViewModel() = DetalleViewModel(application, usuarioRepo, carritoRepo, productoDao)

    @Before fun prepararCorrutinas() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After  fun restaurarCorrutinas() { Dispatchers.resetMain() }

    @Test
    fun cargar_productoActivo_cargaElProducto() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(5) } returns productoDePrueba
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null

        // Actuar
        val vm = crearViewModel()
        vm.cargar(5)
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.producto shouldBe productoDePrueba
        vm.uiState.value.isLoading shouldBe false
    }

    @Test
    fun cargar_productoNoExiste_productoEsNull() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(99) } returns null
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null

        // Actuar
        val vm = crearViewModel()
        vm.cargar(99)
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.producto shouldBe null
    }

    @Test
    fun aumentarCantidad_sinProducto_noHaceNada() = runTest {
        // Preparar — sin producto cargado
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.aumentarCantidad()

        // Verificar — no produce aviso de error (retorna antes)
        vm.uiState.value.cantidad shouldBe 1
    }

    @Test
    fun disminuirCantidad_desdeUno_noBajaDeCero() = runTest {
        coEvery { productoDao.obtenerPorId(5) } returns productoDePrueba
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        vm.cargar(5)
        advanceUntilIdle()

        vm.disminuirCantidad() // cantidad = 1, no debe bajar

        vm.uiState.value.cantidad shouldBe 1
    }

    @Test
    fun avisoMostrado_limpiaMensaje() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()

        vm.avisoMostrado()

        vm.uiState.value.aviso shouldBe null
    }

    @Test
    fun aumentarYDisminuirCantidad_conProducto_actualizaCantidad() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(5) } returns productoDePrueba
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        vm.cargar(5)
        advanceUntilIdle()

        // Actuar
        vm.aumentarCantidad()
        vm.aumentarCantidad()
        vm.disminuirCantidad()

        // Verificar
        vm.uiState.value.cantidad shouldBe 2
    }

    @Test
    fun agregarAlCarrito_sinSesion_muestraAviso() = runTest {
        // Preparar
        coEvery { productoDao.obtenerPorId(5) } returns productoDePrueba
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        vm.cargar(5)
        advanceUntilIdle()

        // Actuar
        vm.agregarAlCarrito()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.aviso?.texto shouldBe "Inicia sesión para agregar productos al carrito."
    }

    @Test
    fun agregarAlCarrito_conSesion_muestraExito() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        coEvery { productoDao.obtenerPorId(5) } returns productoDePrueba
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns usuario
        coEvery { carritoRepo.agregar(1, productoDePrueba, 1) } returns Result.success(Unit)
        val vm = crearViewModel()
        vm.cargar(5)
        advanceUntilIdle()

        // Actuar
        vm.agregarAlCarrito()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.aviso?.exito shouldBe true
    }
}
