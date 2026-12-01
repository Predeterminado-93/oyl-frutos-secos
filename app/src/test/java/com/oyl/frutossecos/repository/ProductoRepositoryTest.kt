package com.OYL.frutossecos.repository

import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.remote.ApiClient
import com.OYL.frutossecos.data.remote.api.ProductApiService
import com.OYL.frutossecos.data.remote.dto.RemoteProductoResponse
import com.OYL.frutossecos.data.repository.ProductoRepository
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test
import retrofit2.Response

/**
 * Pruebas unitarias del repositorio de productos.
 *
 * Preparar  → se programa la respuesta del DAO simulado con MockK.
 * Actuar    → se llama al método real del repositorio.
 * Verificar → se compara el resultado con shouldBe (Kotest).
 *
 * Corre en la JVM (sin emulador), carpeta app/src/test.
 */
class ProductoRepositoryTest {

    // ── Dependencia simulada ──────────────────────────────────────────────────
    private val productoDao = mockk<ProductoDao>()

    // ── Clase bajo prueba (recibe el mock por constructor) ────────────────────
    private val repository = ProductoRepository(productoDao)

    // ── Datos de ejemplo reutilizables ────────────────────────────────────────
    private val productosDePrueba = listOf(
        ProductoEntity(
            id = 1, nombre = "Almendras", descripcion = "Almendras naturales",
            fotoUrl = "", precio = 1200.0, stock = 50, categoria = "Frutos secos", activo = true
        ),
        ProductoEntity(
            id = 2, nombre = "Nueces", descripcion = "Nueces del país",
            fotoUrl = "", precio = 1800.0, stock = 30, categoria = "Frutos secos", activo = true
        )
    )

    // ── Tests ─────────────────────────────────────────────────────────────────

    @Test
    fun todosActivos_devuelveLosProductosDeLaBase() = runTest {
        // Preparar
        every { productoDao.todosActivos() } returns flowOf(productosDePrueba)

        // Actuar
        val resultado = repository.todosActivos().first()

        // Verificar
        resultado shouldBe productosDePrueba
    }

    @Test
    fun todosActivos_llamaAlDaoExactamenteUnaVez() = runTest {
        // Preparar
        every { productoDao.todosActivos() } returns flowOf(productosDePrueba)

        // Actuar
        repository.todosActivos().first()

        // Verificar — el repositorio no debe llamar al DAO más de una vez
        verify(exactly = 1) { productoDao.todosActivos() }
    }

    @Test
    fun todosActivos_cuandoNoHayProductos_devuelveListaVacia() = runTest {
        // Preparar
        every { productoDao.todosActivos() } returns flowOf(emptyList())

        // Actuar
        val resultado = repository.todosActivos().first()

        // Verificar
        resultado shouldBe emptyList()
    }

    @Test
    fun todosActivos_devuelveSoloProductosActivos() = runTest {
        // Preparar — el DAO ya filtra por activo=true; aquí comprobamos el contrato
        every { productoDao.todosActivos() } returns flowOf(productosDePrueba)

        // Actuar
        val resultado = repository.todosActivos().first()

        // Verificar
        resultado.all { it.activo } shouldBe true
    }

    @Test
    fun sincronizarDesdeBackend_sinConexion_noLanzaExcepcion() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val service = mockk<ProductApiService>()
        every { ApiClient.productService } returns service
        coEvery { service.listarProductos() } throws RuntimeException("Sin conexión")

        // Actuar
        repository.sincronizarDesdeBackend()

        // Verificar — no interrumpe el flujo
        verify(exactly = 0) { productoDao.todosActivos() }
        unmockkObject(ApiClient)
    }

    @Test
    fun sincronizarDesdeBackend_respuestaExitosa_insertaEnRoom() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val service = mockk<ProductApiService>()
        every { ApiClient.productService } returns service
        val remotos = listOf(
            RemoteProductoResponse(
                id = 10L, nombre = "Nueces", descripcion = null,
                precio = 2500.0, stock = 12, imagenUrl = "/img/nueces.png",
                categoriaId = 1L, categoriaNombre = null, activo = true
            )
        )
        coEvery { service.listarProductos() } returns Response.success(remotos)
        coEvery { productoDao.insertarTodos(any()) } returns Unit

        // Actuar
        repository.sincronizarDesdeBackend()

        // Verificar
        coVerify(exactly = 1) {
            productoDao.insertarTodos(match { lista ->
                lista.size == 1 &&
                    lista[0].id == 10 &&
                    lista[0].categoria == "Sin categoría" &&
                    lista[0].fotoUrl.endsWith("/img/nueces.png")
            })
        }
        unmockkObject(ApiClient)
    }

    @Test
    fun sincronizarDesdeBackend_respuestaError_noInsertaEnRoom() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val service = mockk<ProductApiService>()
        every { ApiClient.productService } returns service
        coEvery { service.listarProductos() } returns Response.error(500, "Error".toResponseBody())

        // Actuar
        repository.sincronizarDesdeBackend()

        // Verificar
        coVerify(exactly = 0) { productoDao.insertarTodos(any()) }
        unmockkObject(ApiClient)
    }
}
