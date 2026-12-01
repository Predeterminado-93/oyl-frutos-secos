package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.escanerqr.EscanerQrViewModel
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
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
class EscanerQrViewModelTest {

    // --- Preparar ---
    private val application     = mockk<Application>(relaxed = true)
    private val usuarioRepo     = mockk<UsuarioRepository>(relaxed = true)
    private val productoDao     = mockk<ProductoDao>(relaxed = true)

    @Before fun prepararCorrutinas() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After  fun restaurarCorrutinas() { Dispatchers.resetMain() }

    private fun crearViewModel() = EscanerQrViewModel(application, usuarioRepo, productoDao)

    // --- Pruebas ---

    @Test
    fun `estadoInicial noAdminYSinProducto`() = runTest {
        // Preparar — usuario null → esAdmin = false
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.esAdmin shouldBe false
        vm.uiState.value.productoEncontrado shouldBe null
        vm.uiState.value.lecturaExitosa shouldBe false
    }

    @Test
    fun `aumentarStock incrementaStock`() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()
        val stockInicial = vm.uiState.value.nuevoStock

        // Actuar
        vm.aumentarStock()

        // Verificar
        vm.uiState.value.nuevoStock shouldBe stockInicial + 1
    }

    @Test
    fun `disminuirStock cuandoEsCero noVaNegativo`() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar — nuevoStock inicia en 0
        vm.disminuirStock()

        // Verificar
        vm.uiState.value.nuevoStock shouldBe 0
    }

    @Test
    fun `aumentarYDisminuir vuelveAlOriginal`() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.aumentarStock()
        vm.aumentarStock()
        vm.disminuirStock()

        // Verificar
        vm.uiState.value.nuevoStock shouldBe 1
    }

    @Test
    fun `cerrarResultado limpiaPantallaYDesbloquea`() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cerrarResultado()

        // Verificar
        vm.uiState.value.productoEncontrado shouldBe null
        vm.uiState.value.lecturaExitosa shouldBe false
    }

    @Test
    fun `avisoMostrado limpiaMensaje`() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.avisoMostrado()

        // Verificar
        vm.uiState.value.aviso shouldBe null
    }

    @Test
    fun `onCodigoLeido prefijoValido encuentraProductoYGuardaInventarioAdmin`() = runTest {
        // Preparar
        val admin = UsuarioEntity(
            id = 1, nombre = "Admin", alias = "admin", email = "admin@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "ADMIN", sesionActiva = true
        )
        val producto = ProductoEntity(
            id = 5, nombre = "Pistachos", descripcion = "Tostados",
            fotoUrl = "", precio = 3000.0, stock = 10, categoria = "Frutos secos", activo = true
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns admin
        coEvery { productoDao.obtenerPorId(5) } returns producto

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.onCodigoLeido("OYL-PROD-5")
        advanceUntilIdle()
        vm.aumentarStock()
        vm.guardarInventario()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.esAdmin shouldBe true
        vm.uiState.value.productoEncontrado?.stock shouldBe 11
        coVerify { productoDao.actualizarStock(5, 11) }
        vm.uiState.value.aviso?.exito shouldBe true
    }

    @Test
    fun `onCodigoLeido codigoInvalido limpiaErrorLuegoDeDelay`() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        coEvery { productoDao.obtenerPorId(any()) } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.onCodigoLeido("CODIGO-INEXISTENTE")
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.productoEncontrado shouldBe null
        vm.uiState.value.errorCodigo shouldBe null
    }
}
