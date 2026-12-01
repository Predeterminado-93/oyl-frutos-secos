package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.dao.PedidoDao
import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.dao.UsuarioDao
import com.OYL.frutossecos.data.local.entities.PedidoEntity
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.ui.screens.dashboard.DashboardViewModel
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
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
class DashboardViewModelTest {

    // --- Preparar ---
    private val application = mockk<Application>(relaxed = true)
    private val usuarioDao  = mockk<UsuarioDao>(relaxed = true)
    private val productoDao = mockk<ProductoDao>(relaxed = true)
    private val pedidoDao   = mockk<PedidoDao>(relaxed = true)

    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun restaurarCorrutinas() {
        Dispatchers.resetMain()
    }

    private fun crearViewModel() = DashboardViewModel(application, usuarioDao, productoDao, pedidoDao)

    // --- Pruebas ---

    @Test
    fun `sinUsuario esAdminEsFalse`() = runTest {
        // Preparar
        every { usuarioDao.usuarioActivo() } returns flowOf(null)

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.esAdmin shouldBe false
    }

    @Test
    fun `sinUsuario usuarioEsNulo`() = runTest {
        // Preparar
        every { usuarioDao.usuarioActivo() } returns flowOf(null)

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.usuario shouldBe null
    }

    @Test
    fun `sinUsuario productosDestacadosEstaVacio`() = runTest {
        // Preparar
        every { usuarioDao.usuarioActivo() } returns flowOf(null)

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar — sin usuario no se llama observarProductos()
        vm.uiState.value.productosDestacados.size shouldBe 0
    }

    @Test
    fun `sinUsuario pedidosRecientesEstaVacio`() = runTest {
        // Preparar
        every { usuarioDao.usuarioActivo() } returns flowOf(null)

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.pedidosRecientes.size shouldBe 0
    }

    @Test
    fun `sinUsuario pedidosPendientesAdminEstaVacio`() = runTest {
        // Preparar
        every { usuarioDao.usuarioActivo() } returns flowOf(null)

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.pedidosPendientesAdmin.size shouldBe 0
    }

    @Test
    fun `conUsuarioAdmin cargaProductosStockBajoYPedidosPendientes`() = runTest {
        // Preparar
        val admin = UsuarioEntity(
            id = 1, nombre = "Admin", alias = "admin", email = "admin@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "ADMIN", sesionActiva = true
        )
        val prodBajo = ProductoEntity(
            id = 1, nombre = "Pasas", descripcion = "Ricas", fotoUrl = "",
            precio = 1000.0, stock = 3, categoria = "Frutos", activo = true
        )
        val pedido = PedidoEntity(
            id = 1, usuarioId = 2, usuarioAlias = "cli", fecha = 100L,
            estado = "PENDIENTE", total = 2000.0, itemsResumen = "2x Pasas",
            puntoRetiroNombre = "Tienda", metodoEntrega = "RETIRO"
        )
        every { usuarioDao.usuarioActivo() } returns flowOf(admin)
        every { productoDao.todosActivos() } returns flowOf(listOf(prodBajo))
        every { pedidoDao.pedidosPendientes() } returns flowOf(listOf(pedido))

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.esAdmin shouldBe true
        vm.uiState.value.productosDestacados shouldBe listOf(prodBajo)
        vm.uiState.value.productosStockBajo shouldBe listOf(prodBajo)
        vm.uiState.value.pedidosPendientesAdmin shouldBe listOf(pedido)
        vm.uiState.value.isLoading shouldBe false
    }

    @Test
    fun `conUsuarioCliente cargaPedidosRecientes`() = runTest {
        // Preparar
        val cliente = UsuarioEntity(
            id = 2, nombre = "Cli", alias = "cli", email = "cli@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        val pedido = PedidoEntity(
            id = 1, usuarioId = 2, usuarioAlias = "cli", fecha = 100L,
            estado = "ENTREGADO", total = 2000.0, itemsResumen = "2x Pasas",
            puntoRetiroNombre = "Tienda", metodoEntrega = "RETIRO"
        )
        every { usuarioDao.usuarioActivo() } returns flowOf(cliente)
        every { productoDao.todosActivos() } returns flowOf(emptyList())
        every { pedidoDao.pedidosPorUsuario(2) } returns flowOf(listOf(pedido))

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.esAdmin shouldBe false
        vm.uiState.value.pedidosRecientes shouldBe listOf(pedido)
    }
}
