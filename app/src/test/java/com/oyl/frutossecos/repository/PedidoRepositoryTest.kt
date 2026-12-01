package com.OYL.frutossecos.repository

import androidx.room.withTransaction
import com.OYL.frutossecos.data.local.dao.CarritoDao
import com.OYL.frutossecos.data.local.dao.PedidoDao
import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.db.AppDatabase
import com.OYL.frutossecos.data.local.entities.CarritoItemEntity
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.local.entities.UsuarioEntity
import com.OYL.frutossecos.data.remote.ApiClient
import com.OYL.frutossecos.data.remote.api.OrderApiService
import com.OYL.frutossecos.data.remote.dto.RemoteVentaResponse
import com.OYL.frutossecos.data.repository.COSTO_DESPACHO
import com.OYL.frutossecos.data.repository.METODO_DESPACHO
import com.OYL.frutossecos.data.repository.METODO_RETIRO
import com.OYL.frutossecos.data.repository.PedidoRepository
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Before
import org.junit.Test
import retrofit2.Response

class PedidoRepositoryTest {

    // --- Preparar ---
    private val db          = mockk<AppDatabase>(relaxed = true)
    private val productoDao = mockk<ProductoDao>(relaxed = true)
    private val pedidoDao   = mockk<PedidoDao>(relaxed = true)
    private val carritoDao  = mockk<CarritoDao>(relaxed = true)
    private val repository  = PedidoRepository(db)

    private val usuario = UsuarioEntity(
        id = 1, nombre = "Ana Pérez", alias = "ana", email = "ana@oyl.cl",
        password = "123", telefono = "+56911112222", direccion = "Av. 1",
        rol = "CLIENTE", sesionActiva = true
    )

    private val item = CarritoItemEntity(
        id = 1, usuarioId = 1, productoId = 5, productoNombre = "Almendras",
        productoFotoUrl = "", productoPrecio = 2000.0, productoCategoria = "Frutos", cantidad = 3
    )

    @Before
    fun prepararMocks() {
        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { db.withTransaction(any<suspend () -> Any?>()) } coAnswers {
            val block = secondArg<suspend () -> Any?>()
            block.invoke()
        }
        every { db.productoDao() } returns productoDao
        every { db.pedidoDao() } returns pedidoDao
        every { db.carritoDao() } returns carritoDao
    }

    @After
    fun limpiarMocks() {
        unmockkStatic("androidx.room.RoomDatabaseKt")
    }

    // --- Pruebas ---

    @Test
    fun `confirmarPedido carritoVacio retornaFailure`() = runTest {
        // Preparar / Actuar
        val res = repository.confirmarPedido(usuario, emptyList(), METODO_RETIRO, "Tienda", "123")

        // Verificar
        res.isFailure shouldBe true
        res.exceptionOrNull()?.message shouldBe "Tu carrito está vacío."
    }

    @Test
    fun `confirmarPedido despachoExitosoConStockBajoYBackendOk retornaSuccess`() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val orderService = mockk<OrderApiService>()
        every { ApiClient.orderService } returns orderService
        coEvery { orderService.crearVenta(any()) } returns Response.success(
            RemoteVentaResponse(
                id = 77L, usuarioId = 1L, total = 8000.0, estado = "PENDIENTE",
                metodoPago = "TRANSFERENCIA", direccionEntrega = "Av. 1",
                createdAt = null, detalles = emptyList()
            )
        )
        val producto = ProductoEntity(
            id = 5, nombre = "Almendras", descripcion = "", fotoUrl = "",
            precio = 2000.0, stock = 7, stockMinimo = 5, categoria = "Frutos", activo = true
        )
        coEvery { productoDao.obtenerPorId(5) } returns producto
        coEvery { pedidoDao.insertar(any()) } returns 12L

        // Actuar
        val res = repository.confirmarPedido(usuario, listOf(item), METODO_DESPACHO, "Av. 1", "+56911112222")

        // Verificar
        res.isSuccess shouldBe true
        val resultado = res.getOrNull()!!
        resultado.pedido.id shouldBe 12
        resultado.pedido.total shouldBe (6000.0 + COSTO_DESPACHO)
        resultado.productosConStockBajo.size shouldBe 1
        resultado.productosConStockBajo[0].stockNuevo shouldBe 4
        coVerify { productoDao.actualizarStock(5, 4) }
        coVerify { carritoDao.vaciarCarrito(1) }
        unmockkObject(ApiClient)
    }

    @Test
    fun `confirmarPedido retiroSinBackend fallaHttpPeroGuardaEnRoom`() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val orderService = mockk<OrderApiService>()
        every { ApiClient.orderService } returns orderService
        coEvery { orderService.crearVenta(any()) } returns Response.error(500, "Error".toResponseBody())

        val producto = ProductoEntity(
            id = 5, nombre = "Almendras", descripcion = "", fotoUrl = "",
            precio = 2000.0, stock = 20, stockMinimo = 5, categoria = "Frutos", activo = true
        )
        coEvery { productoDao.obtenerPorId(5) } returns producto
        coEvery { pedidoDao.insertar(any()) } returns 15L

        // Actuar
        val res = repository.confirmarPedido(usuario, listOf(item), METODO_RETIRO, "Tienda", "+56911112222")

        // Verificar
        res.isSuccess shouldBe true
        res.getOrNull()?.pedido?.total shouldBe 6000.0
        res.getOrNull()?.productosConStockBajo shouldBe emptyList()
        unmockkObject(ApiClient)
    }

    @Test
    fun `confirmarPedido productoInexistenteInactivoOSinStock retornaFailure`() = runTest {
        // Caso 1: producto no existe
        coEvery { productoDao.obtenerPorId(5) } returns null
        val resNull = repository.confirmarPedido(usuario, listOf(item), METODO_RETIRO, "Tienda", "123")
        resNull.isFailure shouldBe true
        resNull.exceptionOrNull()?.message shouldContain "ya no está disponible"

        // Caso 2: producto inactivo
        val inactivo = ProductoEntity(
            id = 5, nombre = "Almendras", descripcion = "", fotoUrl = "",
            precio = 2000.0, stock = 10, categoria = "Frutos", activo = false
        )
        coEvery { productoDao.obtenerPorId(5) } returns inactivo
        val resInactivo = repository.confirmarPedido(usuario, listOf(item), METODO_RETIRO, "Tienda", "123")
        resInactivo.isFailure shouldBe true

        // Caso 3: stock insuficiente
        val sinStock = inactivo.copy(activo = true, stock = 1)
        coEvery { productoDao.obtenerPorId(5) } returns sinStock
        val resStock = repository.confirmarPedido(usuario, listOf(item), METODO_RETIRO, "Tienda", "123")
        resStock.isFailure shouldBe true
        resStock.exceptionOrNull()?.message shouldContain "Stock insuficiente"
    }

    @Test
    fun `confirmarPedido excepcionInesperada retornaMensajeGenerico`() = runTest {
        // Preparar
        val producto = ProductoEntity(
            id = 5, nombre = "Almendras", descripcion = "", fotoUrl = "",
            precio = 2000.0, stock = 10, categoria = "Frutos", activo = true
        )
        coEvery { productoDao.obtenerPorId(5) } returns producto
        coEvery { pedidoDao.insertar(any()) } throws RuntimeException("DB corrupta")

        // Actuar
        val res = repository.confirmarPedido(usuario, listOf(item), METODO_RETIRO, "Tienda", "123")

        // Verificar
        res.isFailure shouldBe true
        res.exceptionOrNull()?.message shouldBe "No se pudo confirmar el pedido. Inténtalo nuevamente."
    }
}
