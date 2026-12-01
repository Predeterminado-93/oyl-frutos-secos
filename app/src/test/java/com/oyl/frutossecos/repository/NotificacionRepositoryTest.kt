package com.OYL.frutossecos.repository

import com.OYL.frutossecos.data.local.dao.NotificacionDao
import com.OYL.frutossecos.data.local.entities.NotificacionEntity
import com.OYL.frutossecos.data.repository.NotificacionRepository
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class NotificacionRepositoryTest {

    // --- Preparar ---
    private val notificacionDao = mockk<NotificacionDao>(relaxed = true)
    private val repository      = NotificacionRepository(notificacionDao)

    private val notifDePrueba = NotificacionEntity(
        id = 1, usuarioId = 1,
        titulo = "Pedido recibido", mensaje = "Tu pedido fue recibido.",
        tipo = "PEDIDO", leida = false
    )

    // --- Pruebas ---

    @Test
    fun `obtenerNotificaciones retornaFlowDelDao`() = runTest {
        // Preparar
        every { notificacionDao.notificacionesPorUsuario(1) } returns flowOf(listOf(notifDePrueba))

        // Actuar
        val lista = repository.obtenerNotificaciones(1).first()

        // Verificar
        lista shouldBe listOf(notifDePrueba)
    }

    @Test
    fun `obtenerNotificacionesPorTipo filtraPorTipo`() = runTest {
        // Preparar
        every { notificacionDao.notificacionesPorTipo(1, "PEDIDO") } returns flowOf(listOf(notifDePrueba))

        // Actuar
        val lista = repository.obtenerNotificacionesPorTipo(1, "PEDIDO").first()

        // Verificar
        lista shouldBe listOf(notifDePrueba)
    }

    @Test
    fun `contarNoLeidas retornaCantidad`() = runTest {
        // Preparar
        every { notificacionDao.contarNoLeidas(1) } returns flowOf(3)

        // Actuar
        val cantidad = repository.contarNoLeidas(1).first()

        // Verificar
        cantidad shouldBe 3
    }

    @Test
    fun `insertar delegaAlDao`() = runTest {
        // Preparar
        coEvery { notificacionDao.insertar(notifDePrueba) } returns 5L

        // Actuar
        val id = repository.insertar(notifDePrueba)

        // Verificar
        id shouldBe 5L
    }

    @Test
    fun `insertarTodas delegaAlDao`() = runTest {
        // Preparar
        val lista = listOf(notifDePrueba)

        // Actuar
        repository.insertarTodas(lista)

        // Verificar
        coVerify(exactly = 1) { notificacionDao.insertarTodas(lista) }
    }

    @Test
    fun `marcarComoLeida delegaAlDao`() = runTest {
        // Preparar
        coEvery { notificacionDao.marcarComoLeida(1, 1) } returns 1

        // Actuar
        val res = repository.marcarComoLeida(1, 1)

        // Verificar
        res shouldBe 1
    }

    @Test
    fun `marcarTodasComoLeidas delegaAlDao`() = runTest {
        // Preparar
        coEvery { notificacionDao.marcarTodasComoLeidas(1) } returns 4

        // Actuar
        val res = repository.marcarTodasComoLeidas(1)

        // Verificar
        res shouldBe 4
    }

    @Test
    fun `eliminar delegaAlDao`() = runTest {
        // Preparar
        coEvery { notificacionDao.eliminar(1, 1) } returns 1

        // Actuar
        val res = repository.eliminar(1, 1)

        // Verificar
        res shouldBe 1
    }

    @Test
    fun `eliminarTodas delegaAlDao`() = runTest {
        // Preparar
        coEvery { notificacionDao.eliminarTodas(1) } returns 2

        // Actuar
        val res = repository.eliminarTodas(1)

        // Verificar
        res shouldBe 2
    }
}
