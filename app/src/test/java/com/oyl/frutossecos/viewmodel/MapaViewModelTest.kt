package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.dao.PuntoRetiroDao
import com.OYL.frutossecos.ui.screens.mapa.MapaViewModel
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
class MapaViewModelTest {

    // --- Preparar ---
    private val application    = mockk<Application>(relaxed = true)
    private val puntoRetiroDao = mockk<PuntoRetiroDao>(relaxed = true)

    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { puntoRetiroDao.todosLosPuntos() } returns flowOf(emptyList())
    }

    @After
    fun restaurarCorrutinas() {
        Dispatchers.resetMain()
    }

    private fun crearViewModel() = MapaViewModel(application, puntoRetiroDao)

    // --- Pruebas ---

    @Test
    fun `estadoInicial filtroEsTodos`() = runTest {
        // Preparar
        val vm = crearViewModel()

        // Actuar
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.filtroSeleccionado shouldBe "TODOS"
    }

    @Test
    fun `cambiarFiltro actualizaFiltroSeleccionado`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarFiltro("METRO")

        // Verificar
        vm.uiState.value.filtroSeleccionado shouldBe "METRO"
    }

    @Test
    fun `cambiarFiltro aOtraOpcion actualizaFiltro`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarFiltro("TIENDAS")

        // Verificar
        vm.uiState.value.filtroSeleccionado shouldBe "TIENDAS"
    }

    @Test
    fun `estadoInicial puntosEstaVacio`() = runTest {
        // Preparar — mock retorna lista vacía
        val vm = crearViewModel()

        // Actuar
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.puntos.size shouldBe 0
    }

    @Test
    fun `estadoInicial puntoSeleccionadoEsNulo`() = runTest {
        // Preparar
        val vm = crearViewModel()

        // Actuar
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.puntoSeleccionado shouldBe null
    }
}
