package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.perfil.PerfilViewModel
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
class PerfilViewModelTest {

    private val application = mockk<Application>(relaxed = true)
    private val repository = mockk<UsuarioRepository>(relaxed = true)

    private fun crearViewModel() = PerfilViewModel(application, repository)

    @Before fun prepararCorrutinas() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After  fun restaurarCorrutinas() { Dispatchers.resetMain() }

    @Test
    fun sinSesionActiva_muestraError() = runTest {
        // Preparar — sin usuario activo
        coEvery { repository.obtenerUsuarioActivo() } returns null

        // Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.error shouldBe "No hay una sesión activa."
        vm.uiState.value.isLoading shouldBe false
    }

    @Test
    fun actualizarNombre_actualizaEstado() = runTest {
        // Preparar
        coEvery { repository.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.actualizarNombre("María González")

        // Verificar
        vm.uiState.value.nombre shouldBe "María González"
        vm.uiState.value.error shouldBe null
    }

    @Test
    fun actualizarEmail_actualizaEstado() = runTest {
        coEvery { repository.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        vm.actualizarEmail("maria@oyl.cl")

        vm.uiState.value.email shouldBe "maria@oyl.cl"
    }

    @Test
    fun actualizarTelefono_actualizaEstado() = runTest {
        coEvery { repository.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        vm.actualizarTelefono("+56987654321")

        vm.uiState.value.telefono shouldBe "+56987654321"
    }

    @Test
    fun actualizarDireccion_actualizaEstado() = runTest {
        coEvery { repository.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        vm.actualizarDireccion("Calle Falsa 123")

        vm.uiState.value.direccion shouldBe "Calle Falsa 123"
    }

    @Test
    fun limpiarMensajes_borraErrorYMensaje() = runTest {
        coEvery { repository.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()

        vm.limpiarMensajes()

        vm.uiState.value.error shouldBe null
        vm.uiState.value.mensaje shouldBe null
    }

    @Test
    fun conSesionActiva_cargaDatosYGuardaCambios() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Juan", alias = "juan",
            email = "juan@oyl.cl", password = "123", telefono = "999",
            direccion = "Dir 1", rol = "CLIENTE", sesionActiva = true
        )
        val actualizado = usuario.copy(nombre = "Juan Modificado")
        coEvery { repository.obtenerUsuarioActivo() } returns usuario
        coEvery { repository.actualizarPerfil(1, "Juan Modificado", "juan@oyl.cl", "999", "Dir 1") } returns Result.success(actualizado)

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.actualizarNombre("Juan Modificado")
        vm.guardarPerfil()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.usuario shouldBe actualizado
        vm.uiState.value.mensaje shouldBe "Perfil actualizado correctamente."
    }

    @Test
    fun guardarCambios_fallido_muestraError() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Juan", alias = "juan",
            email = "juan@oyl.cl", password = "123", telefono = "999",
            direccion = "Dir 1", rol = "CLIENTE", sesionActiva = true
        )
        coEvery { repository.obtenerUsuarioActivo() } returns usuario
        coEvery { repository.actualizarPerfil(any(), any(), any(), any(), any()) } returns Result.failure(IllegalArgumentException("Email duplicado"))

        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.guardarPerfil()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.error shouldBe "Email duplicado"
    }

    @Test
    fun cerrarSesion_llamaRepositoryYEjecutaCallback() = runTest {
        // Preparar
        coEvery { repository.obtenerUsuarioActivo() } returns null
        val vm = crearViewModel()
        advanceUntilIdle()
        var cerro = false

        // Actuar
        vm.cerrarSesion { cerro = true }
        advanceUntilIdle()

        // Verificar
        coVerify(exactly = 1) { repository.cerrarSesion() }
        cerro shouldBe true
    }
}
