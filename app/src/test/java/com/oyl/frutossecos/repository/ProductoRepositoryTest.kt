package com.OYL.frutossecos.repository

import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.repository.ProductoRepository
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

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
}
