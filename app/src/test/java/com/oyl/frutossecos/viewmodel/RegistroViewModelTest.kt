package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.screens.registro.RegistroViewModel
import io.kotest.matchers.shouldBe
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
class RegistroViewModelTest {

    private val application = mockk<Application>(relaxed = true)
    private val usuarioRepository = mockk<UsuarioRepository>(relaxed = true)

    private fun crearViewModel() = RegistroViewModel(application, usuarioRepository)

    @Before fun prepararCorrutinas() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After  fun restaurarCorrutinas() { Dispatchers.resetMain() }

    @Test
    fun estadoInicial_todosLosCamposVacios() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()

        vm.uiState.value.nombre shouldBe ""
        vm.uiState.value.email shouldBe ""
        vm.uiState.value.registroExitoso shouldBe false
    }

    @Test
    fun onNombreChanged_actualizaNombre() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.onNombreChanged("Juan Pérez")
        vm.uiState.value.nombre shouldBe "Juan Pérez"
    }

    @Test
    fun onEmailChanged_actualizaEmail() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.onEmailChanged("juan@oyl.cl")
        vm.uiState.value.email shouldBe "juan@oyl.cl"
    }

    @Test
    fun onPasswordChanged_actualizaPassword() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.onPasswordChanged("pass1234")
        vm.uiState.value.password shouldBe "pass1234"
    }

    @Test
    fun onTelefonoChanged_actualizaTelefono() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.onTelefonoChanged("+56912345678")
        vm.uiState.value.telefono shouldBe "+56912345678"
    }

    @Test
    fun onDireccionChanged_actualizaDireccion() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.onDireccionChanged("Av. Siempre Viva 742")
        vm.uiState.value.direccion shouldBe "Av. Siempre Viva 742"
    }

    @Test
    fun togglePasswordVisibility_cambiaBandera() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()
        val inicial = vm.uiState.value.passwordVisible
        vm.togglePasswordVisibility()
        vm.uiState.value.passwordVisible shouldBe !inicial
    }

    @Test
    fun registrar_conCamposVacios_muestraErrores() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.registrar { }
        vm.uiState.value.errorNombre shouldBe "El nombre completo es obligatorio."
    }

    @Test
    fun limpiarError_borraTodosLosErrores() = runTest {
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.registrar { } // genera errores
        vm.limpiarError()
        vm.uiState.value.errorMessage shouldBe null
        vm.uiState.value.errorNombre shouldBe null
    }

    @Test
    fun registrar_conCamposInvalidos_marcaTodosLosErrores() = runTest {
        // Preparar
        val vm = crearViewModel()
        vm.onNombreChanged("Ana")
        vm.onAliasChanged("ab")
        vm.onPasswordChanged("12")
        vm.onConfirmPasswordChanged("99")
        vm.onEmailChanged("correo_malo")
        vm.onTelefonoChanged("")
        vm.onDireccionChanged("")
        vm.toggleConfirmPasswordVisibility()

        // Actuar
        vm.registrar { }

        // Verificar
        vm.uiState.value.errorAlias shouldBe "El alias debe tener al menos 3 caracteres."
        vm.uiState.value.errorPassword shouldBe "La contraseña debe tener al menos 4 caracteres."
        vm.uiState.value.errorConfirmPassword shouldBe "Las contraseñas no coinciden."
        vm.uiState.value.errorEmail shouldBe "Ingresa un correo electrónico válido."
        vm.uiState.value.errorTelefono shouldBe "El teléfono de contacto es obligatorio."
        vm.uiState.value.errorDireccion shouldBe "La dirección de entrega es obligatoria."
    }

    @Test
    fun registrar_datosValidos_registroExitoso() = runTest {
        // Preparar
        val usuario = UsuarioEntity(
            id = 5, nombre = "Ana Soto", alias = "anasoto",
            email = "ana@oyl.cl", password = "pass123", telefono = "+56911112222",
            direccion = "Av. 1", rol = "CLIENTE", sesionActiva = true
        )
        coEvery {
            usuarioRepository.registrarCliente(any(), any(), any(), any(), any(), any())
        } returns Result.success(usuario)

        val vm = crearViewModel()
        vm.onNombreChanged("Ana Soto")
        vm.onAliasChanged("anasoto")
        vm.onPasswordChanged("pass123")
        vm.onConfirmPasswordChanged("pass123")
        vm.onEmailChanged("ana@oyl.cl")
        vm.onTelefonoChanged("+56911112222")
        vm.onDireccionChanged("Av. 1")
        var creado: UsuarioEntity? = null

        // Actuar
        vm.registrar { creado = it }
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.registroExitoso shouldBe true
        vm.uiState.value.isLoading shouldBe false
        creado shouldBe usuario
    }

    @Test
    fun registrar_errorDelRepositorio_muestraErrorMessage() = runTest {
        // Preparar
        coEvery {
            usuarioRepository.registrarCliente(any(), any(), any(), any(), any(), any())
        } returns Result.failure(IllegalArgumentException("Correo ya existe"))

        val vm = crearViewModel()
        vm.onNombreChanged("Ana Soto")
        vm.onAliasChanged("anasoto")
        vm.onPasswordChanged("pass123")
        vm.onConfirmPasswordChanged("pass123")
        vm.onEmailChanged("ana@oyl.cl")
        vm.onTelefonoChanged("+56911112222")
        vm.onDireccionChanged("Av. 1")

        // Actuar
        vm.registrar { }
        advanceUntilIdle()

        // Verificar — mensajes con "correo" van a errorEmail
        vm.uiState.value.isLoading shouldBe false
        vm.uiState.value.errorEmail shouldBe "Correo ya existe"
    }
}
