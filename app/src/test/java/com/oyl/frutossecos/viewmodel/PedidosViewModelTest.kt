package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.dao.PedidoDao
import com.OYL.frutossecos.data.local.entities.PedidoEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.remote.ApiClient
import com.OYL.frutossecos.data.remote.dto.RemoteDetalleVentaResponse
import com.OYL.frutossecos.data.remote.dto.RemoteVentaResponse
import com.OYL.frutossecos.data.repository.NotificacionRepository
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.pedidos.PedidosViewModel
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import retrofit2.Response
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
class PedidosViewModelTest {

    // --- Preparar ---
    private val application         = mockk<Application>(relaxed = true)
    private val usuarioRepo         = mockk<UsuarioRepository>(relaxed = true)
    private val notificacionRepo    = mockk<NotificacionRepository>(relaxed = true)
    private val pedidoDao           = mockk<PedidoDao>(relaxed = true)

    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())
        mockkObject(ApiClient)
        every { ApiClient.orderService } returns mockk {
            coEvery { listarVentasPorUsuario(any()) } throws RuntimeException("Sin conexión")
        }
        // obtenerUsuarioActivo es suspend → coEvery
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        every { pedidoDao.todosLosPedidos() } returns flowOf(emptyList())
        every { pedidoDao.pedidosPorUsuario(any()) } returns flowOf(emptyList())
    }

    @After
    fun restaurarCorrutinas() {
        unmockkObject(ApiClient)
        Dispatchers.resetMain()
    }

    private fun crearViewModel() = PedidosViewModel(application, usuarioRepo, notificacionRepo, pedidoDao)

    // --- Pruebas ---

    @Test
    fun `estadoInicial sinSesion muestraErrorDeLogin`() = runTest {
        // Preparar — usuario null configurado en @Before

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.error shouldBe "Inicia sesión para consultar los pedidos."
    }

    @Test
    fun `cambiarFiltro actualizaEstadoFiltro`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarFiltro("PENDIENTE")

        // Verificar
        vm.uiState.value.estadoFiltro shouldBe "PENDIENTE"
    }

    @Test
    fun `cambiarFiltro aTodos restauraFiltroTodos`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.cambiarFiltro("EN_PREPARACION")

        // Actuar
        vm.cambiarFiltro("TODOS")

        // Verificar
        vm.uiState.value.estadoFiltro shouldBe "TODOS"
    }

    @Test
    fun `limpiarMensajes limpiaCamposErrorYMensaje`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.limpiarMensajes()

        // Verificar
        vm.uiState.value.error shouldBe null
        vm.uiState.value.mensaje shouldBe null
    }

    @Test
    fun `estadoInicial esAdministradorEsFalso`() = runTest {
        // Preparar
        val vm = crearViewModel()

        // Actuar
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.esAdministrador shouldBe false
    }

    @Test
    fun `estadoInicial listaDePedidosEstaVacia`() = runTest {
        // Preparar
        val vm = crearViewModel()

        // Actuar
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.pedidos.size shouldBe 0
    }

    @Test
    fun `conUsuarioAdmin cargaTodosLosPedidosYActualizaEstado`() = runTest {
        // Preparar
        val admin = UsuarioEntity(
            id = 1, nombre = "Admin", alias = "admin", email = "admin@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "ADMIN", sesionActiva = true
        )
        val pedido = PedidoEntity(
            id = 10, usuarioId = 2, usuarioAlias = "cli", fecha = 100L,
            estado = "PENDIENTE", total = 5000.0, itemsResumen = "1x Almendras",
            puntoRetiroNombre = "Tienda", metodoEntrega = "RETIRO"
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns admin
        every { pedidoDao.todosLosPedidos() } returns flowOf(listOf(pedido))
        coEvery { pedidoDao.actualizarEstado(10, "EN_PREPARACION") } returns 1

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.actualizarEstado(10, "EN_PREPARACION")
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.esAdministrador shouldBe true
        vm.uiState.value.pedidos shouldBe listOf(pedido)
        vm.uiState.value.mensaje shouldBe "Estado del pedido actualizado."
        coVerify { notificacionRepo.insertar(any()) }
    }

    @Test
    fun `actualizarEstado mismoEstadoONoEncontrado muestraAvisoOError`() = runTest {
        // Preparar
        val admin = UsuarioEntity(
            id = 1, nombre = "Admin", alias = "admin", email = "admin@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "ADMIN", sesionActiva = true
        )
        val pedido = PedidoEntity(
            id = 10, usuarioId = 2, usuarioAlias = "cli", fecha = 100L,
            estado = "PENDIENTE", total = 5000.0, itemsResumen = "1x Almendras",
            puntoRetiroNombre = "Tienda", metodoEntrega = "RETIRO"
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns admin
        every { pedidoDao.todosLosPedidos() } returns flowOf(listOf(pedido))

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar 1: mismo estado
        vm.actualizarEstado(10, "PENDIENTE")
        advanceUntilIdle()
        vm.uiState.value.mensaje shouldBe "El pedido ya tiene ese estado."

        // Actuar 2: pedido inexistente
        vm.actualizarEstado(999, "ENTREGADO")
        advanceUntilIdle()
        vm.uiState.value.error shouldBe "No se encontró el pedido seleccionado."
    }

    @Test
    fun `conUsuarioCliente sincronizaDesdeBackendYCargaSusPedidos`() = runTest {
        // Preparar
        val cliente = UsuarioEntity(
            id = 5, nombre = "Cliente", alias = "cli", email = "cli@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        val remoto = RemoteVentaResponse(
            id = 20L, usuarioId = 5L, total = 3000.0, estado = "PENDIENTE",
            metodoPago = "EFECTIVO", direccionEntrega = "Sucursal", createdAt = null,
            detalles = listOf(RemoteDetalleVentaResponse(1L, 2L, "Nueces", 1500.0, 2, 3000.0))
        )
        val pedidoLocal = PedidoEntity(
            id = 20, usuarioId = 5, usuarioAlias = "cli", fecha = 100L,
            estado = "PENDIENTE", total = 3000.0, itemsResumen = "2x Nueces",
            puntoRetiroNombre = "Sucursal", metodoEntrega = "EFECTIVO"
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns cliente
        every { ApiClient.orderService } returns mockk {
            coEvery { listarVentasPorUsuario(5L) } returns Response.success(listOf(remoto))
        }
        every { pedidoDao.pedidosPorUsuario(5) } returns flowOf(listOf(pedidoLocal))

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.esAdministrador shouldBe false
        vm.uiState.value.pedidos shouldBe listOf(pedidoLocal)
        coVerify(exactly = 1) { pedidoDao.insertar(match { it.id == 20 && it.itemsResumen == "2x Nueces" }) }
    }

    @Test
    fun `cargarPedidos conExcepcion muestraError`() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } throws RuntimeException("Error BD")

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.cargando shouldBe false
        vm.uiState.value.error shouldBe "No se pudieron cargar los pedidos."
    }

    @Test
    fun `actualizarEstado cambiosListoYEntregadoYSinFilasAfectadas`() = runTest {
        // Preparar
        val admin = UsuarioEntity(
            id = 1, nombre = "Admin", alias = "admin", email = "admin@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "ADMIN", sesionActiva = true
        )
        val pedido = PedidoEntity(
            id = 10, usuarioId = 2, usuarioAlias = "cli", fecha = 100L,
            estado = "PENDIENTE", total = 5000.0, itemsResumen = "1x Almendras",
            puntoRetiroNombre = "Tienda", metodoEntrega = "RETIRO"
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns admin
        every { pedidoDao.todosLosPedidos() } returns flowOf(listOf(pedido))
        coEvery { pedidoDao.actualizarEstado(10, "LISTO_RETIRO") } returns 1
        coEvery { pedidoDao.actualizarEstado(10, "ENTREGADO") } returns 0

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar 1: estado inválido no llama al DAO
        vm.actualizarEstado(10, "INVALIDO")
        advanceUntilIdle()
        coVerify(exactly = 0) { pedidoDao.actualizarEstado(10, "INVALIDO") }

        // Actuar 2: LISTO_RETIRO exitoso
        vm.actualizarEstado(10, "LISTO_RETIRO")
        advanceUntilIdle()
        vm.uiState.value.mensaje shouldBe "Estado del pedido actualizado."

        // Actuar 3: filas actualizadas == 0
        vm.actualizarEstado(10, "ENTREGADO")
        advanceUntilIdle()
        vm.uiState.value.error shouldBe "No se encontró el pedido seleccionado."
    }

    @Test
    fun `actualizarEstado comoCliente noEjecutaCambios`() = runTest {
        // Preparar
        val cliente = UsuarioEntity(
            id = 5, nombre = "Cliente", alias = "cli", email = "cli@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns cliente
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.actualizarEstado(10, "ENTREGADO")
        advanceUntilIdle()

        // Verificar
        coVerify(exactly = 0) { pedidoDao.actualizarEstado(any(), any()) }
    }
}
