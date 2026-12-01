package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.entities.CarritoItemEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.CarritoRepository
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.carrito.CarritoViewModel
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

@OptIn(ExperimentalCoroutinesApi::class)
class CarritoViewModelTest {

    private val application    = mockk<Application>(relaxed = true)
    private val usuarioRepo    = mockk<UsuarioRepository>(relaxed = true)
    private val carritoRepo    = mockk<CarritoRepository>(relaxed = true)

    private val itemDePrueba = CarritoItemEntity(
        id = 1, usuarioId = 1, productoId = 10,
        productoNombre = "Almendras", productoPrecio = 1200.0,
        productoFotoUrl = "", productoCategoria = "Frutos secos",
        cantidad = 2
    )

    private fun crearViewModel() = CarritoViewModel(application, usuarioRepo, carritoRepo)

    @Before fun prepararCorrutinas() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After  fun restaurarCorrutinas() { Dispatchers.resetMain() }

    @Test
    fun sinSesion_sinSesionEsTrue() = runTest {
        // Preparar — sin usuario activo
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.sinSesion shouldBe true
        vm.uiState.value.isLoading shouldBe false
    }

    @Test
    fun disminuir_conCantidadUno_noHaceNada() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar — ítem con cantidad 1 no debe ser disminuido
        val item = itemDePrueba.copy(cantidad = 1)
        vm.disminuir(item)
        advanceUntilIdle()

        // Verificar — sin aviso de error (la función retorna antes de llamar al repo)
        vm.uiState.value.aviso shouldBe null
    }

    @Test
    fun avisoMostrado_limpiaMensaje() = runTest {
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        vm.avisoMostrado()

        vm.uiState.value.aviso shouldBe null
    }

    @Test
    fun subtotalCalculadoCorrectamente() {
        // Verificar la propiedad computada del UiState directamente (sin corrutinas)
        val estado = com.OYL.frutossecos.ui.screens.carrito.CarritoUiState(
            items = listOf(
                itemDePrueba.copy(productoPrecio = 1200.0, cantidad = 2),
                itemDePrueba.copy(id = 2, productoPrecio = 500.0, cantidad = 3)
            )
        )
        estado.subtotal shouldBe (1200.0 * 2 + 500.0 * 3)
    }

    @Test
    fun conSesion_cargaItemsYAumentaDisminuyeElimina() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns usuario
        every { carritoRepo.itemsPorUsuario(1) } returns flowOf(listOf(itemDePrueba))
        coEvery { carritoRepo.cambiarCantidad(any(), any()) } returns Result.success(Unit)
        coEvery { carritoRepo.validarDisponibilidad(any()) } returns null

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.aumentar(itemDePrueba)
        vm.disminuir(itemDePrueba)
        vm.eliminar(itemDePrueba)
        var continuo = false
        vm.continuarCompra { continuo = true }
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.items shouldBe listOf(itemDePrueba)
        coVerify { carritoRepo.cambiarCantidad(itemDePrueba, 3) }
        coVerify { carritoRepo.cambiarCantidad(itemDePrueba, 1) }
        coVerify { carritoRepo.eliminar(itemDePrueba) }
        continuo shouldBe true
    }

    @Test
    fun continuarCompra_conProblema_muestraAvisoYNoAvanza() = runTest {
        // Preparar
        coEvery { usuarioRepo.obtenerUsuarioActivo() } returns null
        coEvery { carritoRepo.validarDisponibilidad(any()) } returns "Sin stock"
        val vm = crearViewModel()
        advanceUntilIdle()
        var continuo = false

        // Actuar
        vm.continuarCompra { continuo = true }
        advanceUntilIdle()

        // Verificar
        continuo shouldBe false
        vm.uiState.value.aviso?.texto shouldBe "Sin stock"
    }
}
