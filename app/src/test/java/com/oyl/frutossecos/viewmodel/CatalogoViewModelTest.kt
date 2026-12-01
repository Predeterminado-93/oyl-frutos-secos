package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.CarritoRepository
import com.OYL.frutossecos.data.repository.ProductoRepository
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.catalogo.CatalogoViewModel
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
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

/**
 * Pruebas unitarias del ViewModel del catálogo.
 *
 * Se simulan los tres repositorios con MockK y se controlan
 * las corrutinas con StandardTestDispatcher + advanceUntilIdle().
 *
 * Preparar  → mock de repositorios y Dispatchers.setMain.
 * Actuar    → se crea el ViewModel y se llaman sus métodos.
 * Verificar → se lee uiState y se compara con shouldBe (Kotest).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CatalogoViewModelTest {

    // ── Dependencias simuladas ────────────────────────────────────────────────
    private val application      = mockk<Application>(relaxed = true)
    private val productoRepo     = mockk<ProductoRepository>(relaxed = true)
    private val usuarioRepo      = mockk<UsuarioRepository>(relaxed = true)
    private val carritoRepo      = mockk<CarritoRepository>(relaxed = true)

    // ── Datos de ejemplo ──────────────────────────────────────────────────────
    private val productosDePrueba = listOf(
        ProductoEntity(
            id = 1, nombre = "Almendras", descripcion = "Almendras naturales",
            fotoUrl = "", precio = 1200.0, stock = 50, categoria = "Frutos secos", activo = true
        )
    )

    // ── Helper para crear el ViewModel con los mocks inyectados ───────────────
    private fun crearViewModel() = CatalogoViewModel(
        application      = application,
        productoRepository = productoRepo,
        usuarioRepository  = usuarioRepo,
        carritoRepository  = carritoRepo
    )

    // ── Ciclo de vida de las corrutinas ───────────────────────────────────────
    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun restaurarCorrutinas() {
        Dispatchers.resetMain()
    }

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Test
    fun alCrearse_cargaLosProductos() = runTest {
        // Preparar
        every { productoRepo.todosActivos() } returns flowOf(productosDePrueba)
        every { usuarioRepo.obtenerUsuarioActivoFlow() } returns flowOf(null)

        // Actuar
        val viewModel = crearViewModel()
        advanceUntilIdle()

        // Verificar
        viewModel.uiState.value.productos shouldBe productosDePrueba
    }

    @Test
    fun alCrearse_sinProductos_listaQuedaVacia() = runTest {
        // Preparar
        every { productoRepo.todosActivos() } returns flowOf(emptyList())
        every { usuarioRepo.obtenerUsuarioActivoFlow() } returns flowOf(null)

        // Actuar
        val viewModel = crearViewModel()
        advanceUntilIdle()

        // Verificar
        viewModel.uiState.value.productos.shouldBeEmpty()
    }

    @Test
    fun onBusquedaChanged_actualizaElTextoDeBusqueda() = runTest {
        // Preparar
        every { productoRepo.todosActivos() } returns flowOf(productosDePrueba)
        every { usuarioRepo.obtenerUsuarioActivoFlow() } returns flowOf(null)
        val viewModel = crearViewModel()
        advanceUntilIdle()

        // Actuar
        viewModel.onBusquedaChanged("almendra")

        // Verificar
        viewModel.uiState.value.busqueda shouldBe "almendra"
    }

    @Test
    fun seleccionarCategoria_actualizaLaCategoriaSeleccionada() = runTest {
        // Preparar
        every { productoRepo.todosActivos() } returns flowOf(productosDePrueba)
        every { usuarioRepo.obtenerUsuarioActivoFlow() } returns flowOf(null)
        val viewModel = crearViewModel()
        advanceUntilIdle()

        // Actuar
        viewModel.seleccionarCategoria("Nueces")

        // Verificar
        viewModel.uiState.value.categoriaSeleccionada shouldBe "Nueces"
    }

    @Test
    fun isLoading_esFalseDespuesDeCargarProductos() = runTest {
        // Preparar
        every { productoRepo.todosActivos() } returns flowOf(productosDePrueba)
        every { usuarioRepo.obtenerUsuarioActivoFlow() } returns flowOf(null)

        // Actuar
        val viewModel = crearViewModel()
        advanceUntilIdle()

        // Verificar — isLoading debe ser false una vez que llegan los datos
        viewModel.uiState.value.isLoading shouldBe false
    }

    @Test
    fun refrescar_sincronizaDesdeBackend() = runTest {
        // Preparar
        every { productoRepo.todosActivos() } returns flowOf(productosDePrueba)
        every { usuarioRepo.obtenerUsuarioActivoFlow() } returns flowOf(null)
        val viewModel = crearViewModel()
        advanceUntilIdle()

        // Actuar
        viewModel.refrescar()
        advanceUntilIdle()

        // Verificar
        coVerify(atLeast = 2) { productoRepo.sincronizarDesdeBackend() }
    }

    @Test
    fun agregarAlCarrito_sinYConUsuario_actualizaAviso() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        every { productoRepo.todosActivos() } returns flowOf(productosDePrueba)
        every { usuarioRepo.obtenerUsuarioActivoFlow() } returns flowOf(usuario)
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null andThen usuario
        coEvery { carritoRepo.agregar(1, productosDePrueba.first(), 1) } returns Result.success(Unit)
        val viewModel = crearViewModel()
        advanceUntilIdle()

        // Actuar 1 (sin sesión)
        viewModel.agregarAlCarrito(productosDePrueba.first())
        advanceUntilIdle()
        viewModel.uiState.value.aviso?.texto shouldBe "Inicia sesión para agregar productos al carrito."

        // Actuar 2 (limpiar aviso y con sesión)
        viewModel.avisoMostrado()
        viewModel.uiState.value.aviso shouldBe null

        viewModel.agregarAlCarrito(productosDePrueba.first())
        advanceUntilIdle()

        // Verificar
        viewModel.uiState.value.aviso?.exito shouldBe true
        viewModel.uiState.value.esAdmin shouldBe false
    }
}
