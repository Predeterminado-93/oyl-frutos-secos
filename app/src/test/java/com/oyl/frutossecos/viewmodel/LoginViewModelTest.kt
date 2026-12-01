package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.login.LoginViewModel
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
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
class LoginViewModelTest {

    private val application = mockk<Application>(relaxed = true)
    private val usuarioRepository = mockk<UsuarioRepository>(relaxed = true)

    private fun crearViewModel() = LoginViewModel(application, usuarioRepository)

    @Before fun prepararCorrutinas() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After  fun restaurarCorrutinas() { Dispatchers.resetMain() }

    @Test
    fun estadoInicial_camposVacios() = runTest {
        // Preparar / Actuar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.alias shouldBe ""
        vm.uiState.value.password shouldBe ""
        vm.uiState.value.isLoading shouldBe false
        vm.uiState.value.errorMessage shouldBe null
    }

    @Test
    fun onAliasChanged_actualizaAlias() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.onAliasChanged("admin@oyl.cl")

        // Verificar
        vm.uiState.value.alias shouldBe "admin@oyl.cl"
    }

    @Test
    fun onPasswordChanged_actualizaPassword() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.onPasswordChanged("admin123")

        // Verificar
        vm.uiState.value.password shouldBe "admin123"
    }

    @Test
    fun onRolChanged_actualizaRol() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.onRolChanged("ADMIN")

        // Verificar
        vm.uiState.value.rol shouldBe "ADMIN"
    }

    @Test
    fun togglePasswordVisibility_cambiaBandera() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        val inicial = vm.uiState.value.passwordVisible

        // Actuar
        vm.togglePasswordVisibility()

        // Verificar
        vm.uiState.value.passwordVisible shouldBe !inicial
    }

    @Test
    fun llenarCredencialesDemoAdmin_cargaCredencialesAdmin() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.llenarCredencialesDemoAdmin()

        // Verificar
        vm.uiState.value.alias shouldBe "admin@oyl.cl"
        vm.uiState.value.password shouldBe "admin123"
        vm.uiState.value.rol shouldBe "ADMIN"
    }

    @Test
    fun llenarCredencialesDemoCliente_cargaCredencialesCliente() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.llenarCredencialesDemoCliente()

        // Verificar
        vm.uiState.value.alias shouldBe "cliente@oyl.cl"
        vm.uiState.value.password shouldBe "cliente123"
        vm.uiState.value.rol shouldBe "CLIENTE"
    }

    @Test
    fun limpiarError_eliminaMensajeDeError() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.limpiarError()

        // Verificar
        vm.uiState.value.errorMessage shouldBe null
    }

    @Test
    fun iniciarSesion_exitosa_actualizaUsuarioYInvocaCallback() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 1, nombre = "Admin", alias = "admin@oyl.cl",
            email = "admin@oyl.cl", password = "123", telefono = "123",
            direccion = "Dir", rol = "ADMIN", sesionActiva = true
        )
        coEvery { usuarioRepository.login("admin@oyl.cl", "admin123", "ADMIN") } returns Result.success(usuario)
        val vm = crearViewModel()
        vm.llenarCredencialesDemoAdmin()
        var autenticado: UsuarioEntity? = null

        // Actuar
        vm.iniciarSesion { autenticado = it }
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.isLoading shouldBe false
        vm.uiState.value.usuarioAutenticado shouldBe usuario
        autenticado shouldBe usuario
    }

    @Test
    fun iniciarSesion_fallida_muestraErrorMessage() = runTest {
        // Preparar
        coEvery { usuarioRepository.login(any(), any(), any()) } returns Result.failure(IllegalArgumentException("Credenciales inválidas"))
        val vm = crearViewModel()
        vm.onAliasChanged("mal@oyl.cl")
        vm.onPasswordChanged("mala")

        // Actuar
        vm.iniciarSesion { }
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.isLoading shouldBe false
        vm.uiState.value.errorMessage shouldBe "Credenciales inválidas"
    }
}
