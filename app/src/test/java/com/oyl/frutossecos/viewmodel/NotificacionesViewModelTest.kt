package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.dao.UsuarioDao
import com.OYL.frutossecos.data.local.entities.NotificacionEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.NotificacionRepository
import com.OYL.frutossecos.ui.screens.notificaciones.NotificacionesViewModel
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flow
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
class NotificacionesViewModelTest {

    // --- Preparar ---
    private val application = mockk<Application>(relaxed = true)
    private val repository  = mockk<NotificacionRepository>(relaxed = true)
    private val usuarioDao  = mockk<UsuarioDao>(relaxed = true)

    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())
        // Configurar ANTES de crear el VM para que el collect lo reciba correctamente
        every { usuarioDao.usuarioActivo() } returns flowOf(null)
    }

    @After
    fun restaurarCorrutinas() {
        Dispatchers.resetMain()
    }

    private fun crearViewModel() = NotificacionesViewModel(application, repository, usuarioDao)

    // --- Pruebas ---

    @Test
    fun `sinUsuarioActivo listaVacia`() = runTest {
        // Preparar — mock ya configurado en @Before

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar — sin usuario la lista debe estar vacía
        vm.uiState.value.notificaciones.shouldBeEmpty()
    }

    @Test
    fun `limpiarError borraElError`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.limpiarError()

        // Verificar
        vm.uiState.value.error shouldBe null
    }

    @Test
    fun `estadoInicial noLeidasEsCero`() = runTest {
        // Preparar
        val vm = crearViewModel()

        // Actuar
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.noLeidas shouldBe 0
    }

    @Test
    fun `conUsuarioActivo cargaNotificacionesYNoLeidas`() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        val notif = NotificacionEntity(
            id = 10, usuarioId = 1, titulo = "Pedido", mensaje = "Listo", tipo = "PEDIDO", leida = false
        )
        every { usuarioDao.usuarioActivo() } returns flowOf(usuario)
        every { repository.obtenerNotificaciones(1) } returns flowOf(listOf(notif))
        every { repository.contarNoLeidas(1) } returns flowOf(1)

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.notificaciones shouldBe listOf(notif)
        vm.uiState.value.noLeidas shouldBe 1
        vm.uiState.value.isLoading shouldBe false
    }

    @Test
    fun `accionesNotificaciones deleganAlRepositorio`() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        every { usuarioDao.usuarioActivo() } returns flowOf(usuario)
        every { repository.obtenerNotificaciones(1) } returns flowOf(emptyList())
        every { repository.contarNoLeidas(1) } returns flowOf(0)

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.marcarComoLeida(10)
        vm.marcarTodasComoLeidas()
        vm.eliminar(10)
        vm.eliminarTodas()
        advanceUntilIdle()

        // Verificar
        coVerify { repository.marcarComoLeida(10, 1) }
        coVerify { repository.marcarTodasComoLeidas(1) }
        coVerify { repository.eliminar(10, 1) }
        coVerify { repository.eliminarTodas(1) }
    }

    @Test
    fun `flujosConError actualizanMensajeDeError`() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        every { usuarioDao.usuarioActivo() } returns flowOf(usuario)
        every { repository.obtenerNotificaciones(1) } returns flow { throw RuntimeException("Error flujo") }
        every { repository.contarNoLeidas(1) } returns flow { throw RuntimeException("Error contador") }

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.isLoading shouldBe false
        vm.uiState.value.error shouldBe "No se pudo actualizar el contador de notificaciones."
    }

    @Test
    fun `accionesConExcepcion muestranMensajesDeError`() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Ana", alias = "ana", email = "ana@oyl.cl",
            password = "123", telefono = "123", direccion = "Dir", rol = "CLIENTE", sesionActiva = true
        )
        every { usuarioDao.usuarioActivo() } returns flowOf(usuario)
        every { repository.obtenerNotificaciones(1) } returns flowOf(emptyList())
        every { repository.contarNoLeidas(1) } returns flowOf(0)
        coEvery { repository.marcarComoLeida(any(), any()) } throws RuntimeException("err")
        coEvery { repository.marcarTodasComoLeidas(any()) } throws RuntimeException("err")
        coEvery { repository.eliminar(any(), any()) } throws RuntimeException("err")
        coEvery { repository.eliminarTodas(any()) } throws RuntimeException("err")

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar / Verificar cada acción
        vm.marcarComoLeida(1)
        advanceUntilIdle()
        vm.uiState.value.error shouldBe "No se pudo marcar la notificación como leída."

        vm.marcarTodasComoLeidas()
        advanceUntilIdle()
        vm.uiState.value.error shouldBe "No se pudieron marcar las notificaciones."

        vm.eliminar(1)
        advanceUntilIdle()
        vm.uiState.value.error shouldBe "No se pudo eliminar la notificación."

        vm.eliminarTodas()
        advanceUntilIdle()
        vm.uiState.value.error shouldBe "No se pudieron eliminar las notificaciones."
    }
}
