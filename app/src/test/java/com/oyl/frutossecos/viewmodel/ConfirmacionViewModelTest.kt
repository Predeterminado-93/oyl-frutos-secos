package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.dao.PuntoRetiroDao
import com.OYL.frutossecos.data.local.dao.UsuarioDao
import com.OYL.frutossecos.data.local.entities.CarritoItemEntity
import com.OYL.frutossecos.data.local.entities.PedidoEntity
import com.OYL.frutossecos.data.local.entities.PuntoRetiroEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.CarritoRepository
import com.OYL.frutossecos.data.repository.METODO_DESPACHO
import com.OYL.frutossecos.data.repository.METODO_RETIRO
import com.OYL.frutossecos.data.repository.NotificacionRepository
import com.OYL.frutossecos.data.repository.PedidoConfirmacionResultado
import com.OYL.frutossecos.data.repository.PedidoRepository
import com.OYL.frutossecos.data.repository.ProductoConStockBajo
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.confirmacion.ConfirmacionViewModel
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.coVerify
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
class ConfirmacionViewModelTest {

    // --- Preparar ---
    private val application      = mockk<Application>(relaxed = true)
    private val usuarioRepo      = mockk<UsuarioRepository>(relaxed = true)
    private val carritoRepo      = mockk<CarritoRepository>(relaxed = true)
    private val pedidoRepo       = mockk<PedidoRepository>(relaxed = true)
    private val notificacionRepo = mockk<NotificacionRepository>(relaxed = true)
    private val puntoRetiroDao   = mockk<PuntoRetiroDao>(relaxed = true)
    private val usuarioDao       = mockk<UsuarioDao>(relaxed = true)

    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())
        // Configurar mocks ANTES de crear el VM
        every { puntoRetiroDao.todosLosPuntos() } returns flowOf(emptyList())
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
    }

    @After
    fun restaurarCorrutinas() {
        Dispatchers.resetMain()
    }

    private fun crearViewModel() = ConfirmacionViewModel(
        application, usuarioRepo, carritoRepo, pedidoRepo, notificacionRepo, puntoRetiroDao, usuarioDao
    )

    // --- Pruebas ---

    @Test
    fun `sinSesion muestraErrorDeLogin`() = runTest {
        // Preparar — mock ya configurado en @Before

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.errorMessage shouldBe "Inicia sesión para confirmar tu pedido."
    }

    @Test
    fun `seleccionarMetodo actualizaMetodoEntrega`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.seleccionarMetodo(METODO_DESPACHO)

        // Verificar
        vm.uiState.value.metodoEntrega shouldBe METODO_DESPACHO
    }

    @Test
    fun `seleccionarMetodo limpiaMensajeDeError`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.seleccionarMetodo(METODO_RETIRO)

        // Verificar — al cambiar método se borra el error
        vm.uiState.value.errorMessage shouldBe null
    }

    @Test
    fun `onTelefonoChanged actualizaTelefono`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.onTelefonoChanged("+56912345678")

        // Verificar
        vm.uiState.value.telefono shouldBe "+56912345678"
    }

    @Test
    fun `estadoInicial metodoEsRetiro`() = runTest {
        // Preparar
        val vm = crearViewModel()

        // Actuar
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.metodoEntrega shouldBe METODO_RETIRO
    }

    @Test
    fun `confirmar sinUsuario muestraError`() = runTest {
        // Preparar — usuarioActual es null
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.confirmar()

        // Verificar
        vm.uiState.value.errorMessage shouldNotBe null
    }

    @Test
    fun `confirmar conUsuarioEItems exitoso confirmaPedidoYNotifica`() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "+56911112222", direccion = "Av. 1", rol = "CLIENTE", sesionActiva = true
        )
        val admin = usuario.copy(id = 99, alias = "admin", rol = "ADMIN")
        val punto = PuntoRetiroEntity(
            id = 1, nombre = "Tienda Centro", tipo = "TIENDA_FISICA",
            direccion = "Centro 10", comuna = "Santiago",
            latitud = -33.4, longitud = -70.6, horario = "9-18",
            telefono = "+56900000000", indicaciones = "Local 1", esTiendaPrincipal = true
        )
        val item = CarritoItemEntity(
            id = 1, usuarioId = 1, productoId = 5, productoNombre = "Nueces",
            productoFotoUrl = "", productoPrecio = 2000.0, productoCategoria = "Frutos", cantidad = 2
        )
        val pedido = PedidoEntity(
            id = 50, usuarioId = 1, usuarioAlias = "ana", fecha = 100L,
            estado = "PENDIENTE", total = 4000.0, itemsResumen = "2x Nueces",
            puntoRetiroNombre = "Tienda Centro", metodoEntrega = METODO_RETIRO
        )
        val resultado = PedidoConfirmacionResultado(
            pedido = pedido,
            productosConStockBajo = listOf(ProductoConStockBajo("Nueces", 3, 5))
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns usuario
        every { puntoRetiroDao.todosLosPuntos() } returns flowOf(listOf(punto))
        every { carritoRepo.itemsPorUsuario(1) } returns flowOf(listOf(item))
        coEvery { usuarioDao.obtenerPorAlias("admin") } returns admin
        coEvery { pedidoRepo.confirmarPedido(usuario, listOf(item), METODO_RETIRO, "Tienda Centro", "+56911112222") } returns Result.success(resultado)

        val vm = crearViewModel()
        advanceUntilIdle()
        vm.seleccionarPunto(punto)

        // Actuar
        vm.confirmar()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.pedidoConfirmado shouldBe pedido
        vm.uiState.value.isEnviando shouldBe false
        coVerify(exactly = 2) { notificacionRepo.insertar(any()) }
    }

    @Test
    fun `confirmar conCarritoVacioOTelefonoVacio muestraError`() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "", direccion = "Av. 1", rol = "CLIENTE", sesionActiva = true
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns usuario
        every { carritoRepo.itemsPorUsuario(1) } returns flowOf(emptyList())

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.confirmar()

        // Verificar
        vm.uiState.value.errorMessage shouldBe "Tu carrito está vacío."
    }
}
