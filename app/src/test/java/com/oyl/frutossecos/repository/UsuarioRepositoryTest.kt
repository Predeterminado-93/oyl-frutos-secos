package com.OYL.frutossecos.repository

import com.OYL.frutossecos.data.local.dao.UsuarioDao
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.remote.ApiClient
import com.OYL.frutossecos.data.remote.api.AuthApiService
import com.OYL.frutossecos.data.remote.dto.RemoteLoginResponse
import com.OYL.frutossecos.data.remote.dto.RemoteUsuarioResponse
import com.OYL.frutossecos.data.repository.UsuarioRepository
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import retrofit2.Response

class UsuarioRepositoryTest {

    // --- Preparar ---
    private val usuarioDao = mockk<UsuarioDao>(relaxed = true)
    private val repository = UsuarioRepository(usuarioDao)

    private val usuarioDePrueba = UsuarioEntity(
        id = 1, nombre = "Juan Pérez", alias = "juan",
        email = "juan@oyl.cl", password = "secret",
        telefono = "+56912345678", direccion = "Calle 1",
        rol = "CLIENTE", sesionActiva = true
    )

    // --- Pruebas ---

    @Test
    fun `login camposVacios retornaFailure`() = runTest {
        // Preparar / Actuar
        val res = repository.login("", "1234", "CLIENTE")

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `login fallbackRoom usuarioValido retornaSuccess`() = runTest {
        // Preparar — sin backend (cae al fallback de Room local)
        coEvery { usuarioDao.obtenerPorAlias("juan") } returns usuarioDePrueba

        // Actuar
        val res = repository.login("juan", "secret", "CLIENTE")

        // Verificar
        res.isSuccess shouldBe true
        res.getOrNull()?.alias shouldBe "juan"
        coVerify { usuarioDao.activarSesion(1) }
    }

    @Test
    fun `login fallbackRoom passwordIncorrecta retornaFailure`() = runTest {
        // Preparar
        coEvery { usuarioDao.obtenerPorAlias("juan") } returns usuarioDePrueba

        // Actuar
        val res = repository.login("juan", "otra", "CLIENTE")

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `login fallbackRoom rolDistinto retornaFailure`() = runTest {
        // Preparar
        coEvery { usuarioDao.obtenerPorAlias("juan") } returns usuarioDePrueba

        // Actuar
        val res = repository.login("juan", "secret", "ADMIN")

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `login fallbackRoom usuarioNoExiste retornaFailure`() = runTest {
        // Preparar
        coEvery { usuarioDao.obtenerPorAlias("nadie") } returns null
        coEvery { usuarioDao.obtenerPorEmail("nadie") } returns null

        // Actuar
        val res = repository.login("nadie", "secret", "CLIENTE")

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `registrarCliente camposInvalidos retornaFailure`() = runTest {
        // Preparar / Actuar / Verificar
        repository.registrarCliente("", "alias", "1234", "a@b.cl", "123", "Dir").isFailure shouldBe true
        repository.registrarCliente("Ana", "ab", "1234", "a@b.cl", "123", "Dir").isFailure shouldBe true
        repository.registrarCliente("Ana", "ana1", "12", "a@b.cl", "123", "Dir").isFailure shouldBe true
        repository.registrarCliente("Ana", "ana1", "1234", "invalido", "123", "Dir").isFailure shouldBe true
        repository.registrarCliente("Ana", "ana1", "1234", "a@b.cl", "", "Dir").isFailure shouldBe true
        repository.registrarCliente("Ana", "ana1", "1234", "a@b.cl", "123", "").isFailure shouldBe true
    }

    @Test
    fun `registrarCliente aliasDuplicado retornaFailure`() = runTest {
        // Preparar
        coEvery { usuarioDao.obtenerPorAlias("juan") } returns usuarioDePrueba

        // Actuar
        val res = repository.registrarCliente("Juan", "juan", "1234", "nuevo@oyl.cl", "123", "Dir")

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `registrarCliente datosValidos guardaEnRoomYRetornaSuccess`() = runTest {
        // Preparar
        coEvery { usuarioDao.obtenerPorAlias("maria") } returns null
        coEvery { usuarioDao.obtenerPorEmail("maria@oyl.cl") } returns null
        coEvery { usuarioDao.insertar(any()) } returns 2L

        // Actuar
        val res = repository.registrarCliente("María López", "maria", "1234", "maria@oyl.cl", "987654321", "Av 2")

        // Verificar
        res.isSuccess shouldBe true
        res.getOrNull()?.id shouldBe 2
        coVerify { usuarioDao.activarSesion(2) }
    }

    @Test
    fun `actualizarPerfil datosValidos actualizaUsuario`() = runTest {
        // Preparar
        coEvery { usuarioDao.obtenerPorId(1) } returns usuarioDePrueba
        coEvery { usuarioDao.obtenerPorEmail("nuevo@oyl.cl") } returns null

        // Actuar
        val res = repository.actualizarPerfil(1, "Juan Actualizado", "nuevo@oyl.cl", "999", "Nueva Dir")

        // Verificar
        res.isSuccess shouldBe true
        res.getOrNull()?.nombre shouldBe "Juan Actualizado"
        coVerify { usuarioDao.actualizar(any()) }
    }

    @Test
    fun `actualizarPerfil emailDeOtroUsuario retornaFailure`() = runTest {
        // Preparar
        coEvery { usuarioDao.obtenerPorId(1) } returns usuarioDePrueba
        coEvery { usuarioDao.obtenerPorEmail("otro@oyl.cl") } returns usuarioDePrueba.copy(id = 2)

        // Actuar
        val res = repository.actualizarPerfil(1, "Juan", "otro@oyl.cl", "999", "Dir")

        // Verificar
        res.isFailure shouldBe true
    }

    @Test
    fun `obtenerUsuarioActivoFlowYDirecto delegaAlDao`() = runTest {
        // Preparar
        every { usuarioDao.usuarioActivo() } returns flowOf(usuarioDePrueba)
        coEvery { usuarioDao.obtenerUsuarioActivo() } returns usuarioDePrueba

        // Actuar / Verificar
        repository.obtenerUsuarioActivoFlow().first() shouldBe usuarioDePrueba
        repository.obtenerUsuarioActivo() shouldBe usuarioDePrueba
    }

    @Test
    fun `cerrarSesion llamaCerrarTodasLasSesiones`() = runTest {
        // Preparar / Actuar
        repository.cerrarSesion()

        // Verificar
        coVerify(exactly = 1) { usuarioDao.cerrarTodasLasSesiones() }
    }

    @Test
    fun `login backendExitoso usuarioNuevo guardaYRetornaSuccess`() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val auth = mockk<AuthApiService>()
        every { ApiClient.authService } returns auth
        val remoto = RemoteLoginResponse(
            token = "jwt", tipo = "Bearer",
            usuario = RemoteUsuarioResponse(
                id = 10L, nombre = "Carlos", apellido = "Soto",
                email = "carlos@oyl.cl", telefono = "+5691", direccion = "Calle 5",
                rol = "ROLE_CLIENTE", activo = true
            )
        )
        coEvery { auth.login(any()) } returns Response.success(remoto)
        coEvery { usuarioDao.obtenerPorEmail("carlos@oyl.cl") } returns null
        coEvery { usuarioDao.insertar(any()) } returns 10L

        // Actuar
        val res = repository.login("carlos@oyl.cl", "secret", "CLIENTE")

        // Verificar
        res.isSuccess shouldBe true
        res.getOrNull()?.id shouldBe 10
        coVerify { usuarioDao.activarSesion(10) }
        unmockkObject(ApiClient)
    }

    @Test
    fun `login backendExitoso usuarioExistenteYRolIncorrecto`() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val auth = mockk<AuthApiService>()
        every { ApiClient.authService } returns auth
        val remotoAdmin = RemoteLoginResponse(
            token = "jwt", tipo = "Bearer",
            usuario = RemoteUsuarioResponse(
                id = 1L, nombre = "Admin", apellido = "OYL",
                email = "admin@oyl.cl", telefono = null, direccion = null,
                rol = "ADMIN", activo = true
            )
        )
        coEvery { auth.login(any()) } returns Response.success(remotoAdmin)
        coEvery { usuarioDao.obtenerPorEmail("admin@oyl.cl") } returns usuarioDePrueba.copy(id = 1, rol = "ADMIN")

        // Actuar 1: rol incorrecto (pide CLIENTE pero es ADMIN)
        val err = repository.login("admin", "1234", "CLIENTE")
        err.isFailure shouldBe true

        // Actuar 2: rol ADMIN correcto con usuario existente
        val ok = repository.login("admin", "1234", "ADMIN")
        ok.isSuccess shouldBe true
        coVerify { usuarioDao.actualizar(any()) }
        unmockkObject(ApiClient)
    }

    @Test
    fun `registrarCliente backendExitosoYErrores409y400`() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val auth = mockk<AuthApiService>()
        every { ApiClient.authService } returns auth
        coEvery { usuarioDao.obtenerPorAlias(any()) } returns null
        coEvery { usuarioDao.obtenerPorEmail(any()) } returns null

        // Actuar 1: backend 409 correo duplicado
        coEvery { auth.register(any()) } returns Response.error(409, "El correo ya existe".toResponseBody())
        val res409 = repository.registrarCliente("Pedro", "pedro", "1234", "pedro@oyl.cl", "999", "Dir")
        res409.isFailure shouldBe true

        // Actuar 2: backend 400
        coEvery { auth.register(any()) } returns Response.error(400, "{\"message\":\"bad\"}".toResponseBody())
        val res400 = repository.registrarCliente("Pedro", "pedro", "1234", "pedro@oyl.cl", "999", "Dir")
        res400.isFailure shouldBe true

        // Actuar 3: backend 200 OK
        coEvery { auth.register(any()) } returns Response.success(
            RemoteUsuarioResponse(55L, "Pedro", "Gomez", "pedro@oyl.cl", "999", "Dir", "CLIENTE", true)
        )
        coEvery { usuarioDao.insertar(any()) } returns 55L
        val resOk = repository.registrarCliente("Pedro Gomez", "pedro", "1234", "pedro@oyl.cl", "999", "Dir")
        resOk.isSuccess shouldBe true
        resOk.getOrNull()?.id shouldBe 55
        unmockkObject(ApiClient)
    }

    @Test
    fun `actualizarPerfil validacionesYUsuarioNoEncontrado retornanFailure`() = runTest {
        // Preparar
        coEvery { usuarioDao.obtenerPorId(99) } returns null

        // Actuar / Verificar
        repository.actualizarPerfil(1, "", "a@b.cl", "123", "Dir").isFailure shouldBe true
        repository.actualizarPerfil(1, "Ana", "mal", "123", "Dir").isFailure shouldBe true
        repository.actualizarPerfil(1, "Ana", "a@b.cl", "", "Dir").isFailure shouldBe true
        repository.actualizarPerfil(1, "Ana", "a@b.cl", "123", "").isFailure shouldBe true
        repository.actualizarPerfil(99, "Ana", "a@b.cl", "123", "Dir").isFailure shouldBe true
    }
}
