package com.OYL.frutossecos.viewmodel

import android.app.Application
import com.OYL.frutossecos.data.local.dao.ProductoDao
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.remote.ApiClient
import com.OYL.frutossecos.data.remote.api.ProductApiService
import com.OYL.frutossecos.data.remote.dto.RemoteProductoResponse
import com.OYL.frutossecos.ui.screens.gestionproductos.GestionProductosViewModel
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import retrofit2.Response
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
class GestionProductosViewModelTest {

    // --- Preparar ---
    private val application = mockk<Application>(relaxed = true)
    private val productoDao = mockk<ProductoDao>(relaxed = true)

    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { productoDao.todos() } returns flowOf(emptyList())
    }

    @After
    fun restaurarCorrutinas() {
        Dispatchers.resetMain()
    }

    private fun crearViewModel() = GestionProductosViewModel(application, productoDao)

    // --- Pruebas ---

    @Test
    fun `estadoInicial formularioOculto`() = runTest {
        // Preparar
        val vm = crearViewModel()

        // Actuar
        advanceUntilIdle()

        // Verificar
        vm.uiState.value.mostrarFormulario shouldBe false
    }

    @Test
    fun `cambiarBusqueda actualizaTexto`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarBusqueda("pistachos")

        // Verificar
        vm.uiState.value.busqueda shouldBe "pistachos"
    }

    @Test
    fun `nuevoProducto muestraFormulario`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.nuevoProducto()

        // Verificar
        vm.uiState.value.mostrarFormulario shouldBe true
        vm.uiState.value.productoEditando shouldBe null
    }

    @Test
    fun `editarProducto cargaDatosEnFormulario`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        val p = ProductoEntity(
            id = 7, nombre = "Mix Semillas", descripcion = "Variado",
            fotoUrl = "", precio = 2500.0, stock = 20, categoria = "Semillas", activo = true
        )

        // Actuar
        vm.editarProducto(p)

        // Verificar
        vm.uiState.value.mostrarFormulario shouldBe true
        vm.uiState.value.nombre shouldBe "Mix Semillas"
        vm.uiState.value.precio shouldBe "2500.0"
    }

    @Test
    fun `cambiarNombre actualizaEstado`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarNombre("Chía Negra")

        // Verificar
        vm.uiState.value.nombre shouldBe "Chía Negra"
    }

    @Test
    fun `cambiarPrecio actualizaEstado`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarPrecio("1500")

        // Verificar
        vm.uiState.value.precio shouldBe "1500"
    }

    @Test
    fun `cerrarFormulario ocultaFormulario`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.nuevoProducto()

        // Actuar
        vm.cerrarFormulario()

        // Verificar
        vm.uiState.value.mostrarFormulario shouldBe false
    }

    @Test
    fun `guardarProducto conNombreVacio muestraError`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.guardarProducto()

        // Verificar
        vm.uiState.value.error shouldBe "Completa el nombre y la descripción."
    }

    @Test
    fun `guardarProducto conPrecioInvalido muestraError`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.cambiarNombre("Producto")
        vm.cambiarDescripcion("Descripción")
        vm.cambiarPrecio("-100")

        // Actuar
        vm.guardarProducto()

        // Verificar
        vm.uiState.value.error shouldBe "Ingresa un precio mayor que cero."
    }

    @Test
    fun `limpiarError borraMensajeDeError`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.guardarProducto() // genera error

        // Actuar
        vm.limpiarError()

        // Verificar
        vm.uiState.value.error shouldBe null
    }

    @Test
    fun `settersFormulario actualizanEstado`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarFotoUrl("https://img.test/a.jpg")
        vm.cambiarStock("15")
        vm.cambiarStockMinimo("3")
        vm.cambiarStockMinimo("abc") // no numérico no cambia
        vm.cambiarCategoria("Semillas")
        vm.cambiarPeso("500g")
        vm.cambiarOrigen("Importado")
        vm.cambiarActivo(false)

        // Verificar
        vm.uiState.value.fotoUrl shouldBe "https://img.test/a.jpg"
        vm.uiState.value.stock shouldBe "15"
        vm.uiState.value.stockMinimo shouldBe "3"
        vm.uiState.value.categoria shouldBe "Semillas"
        vm.uiState.value.peso shouldBe "500g"
        vm.uiState.value.origen shouldBe "Importado"
        vm.uiState.value.activo shouldBe false
    }

    @Test
    fun `guardarProducto editarExistente actualizaEnDaoYCierraFormulario`() = runTest {
        // Preparar
        val p = ProductoEntity(
            id = 7, nombre = "Mix", descripcion = "Desc",
            fotoUrl = "", precio = 2000.0, stock = 10, categoria = "Semillas", activo = true
        )
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.editarProducto(p)
        vm.cambiarNombre("Mix Editado")

        // Actuar
        vm.guardarProducto()
        advanceUntilIdle()

        // Verificar
        coVerify(exactly = 1) { productoDao.actualizar(match { it.id == 7 && it.nombre == "Mix Editado" }) }
        vm.uiState.value.mostrarFormulario shouldBe false
    }

    @Test
    fun `cambiarEstado invierteActivoEnDao`() = runTest {
        // Preparar
        val p = ProductoEntity(
            id = 7, nombre = "Mix", descripcion = "Desc",
            fotoUrl = "", precio = 2000.0, stock = 10, categoria = "Semillas", activo = true
        )
        val vm = crearViewModel()
        advanceUntilIdle()

        // Actuar
        vm.cambiarEstado(p)
        advanceUntilIdle()

        // Verificar
        coVerify(exactly = 1) { productoDao.actualizar(match { it.id == 7 && !it.activo }) }
    }

    @Test
    fun `guardarProducto validacionesStockStockMinimoYCategoria`() = runTest {
        // Preparar
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.cambiarNombre("Maní")
        vm.cambiarDescripcion("Tostado")
        vm.cambiarPrecio("1000")

        // Stock inválido
        vm.cambiarStock("-1")
        vm.guardarProducto()
        vm.uiState.value.error shouldBe "El stock debe ser un número igual o mayor que cero."

        // Stock mínimo inválido (vacío)
        vm.cambiarStock("10")
        vm.cambiarStockMinimo("")
        vm.guardarProducto()
        vm.uiState.value.error shouldBe "El stock mínimo debe ser un número igual o mayor que cero."

        // Categoría o peso en blanco
        vm.cambiarStockMinimo("2")
        vm.cambiarCategoria("")
        vm.guardarProducto()
        vm.uiState.value.error shouldBe "Completa la categoría y la presentación."
    }

    @Test
    fun `guardarProducto nuevoConBackendExitoso insertaConIdRemoto`() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val serviceMock = mockk<ProductApiService>()
        every { ApiClient.productService } returns serviceMock
        coEvery { serviceMock.crearProducto(any()) } returns Response.success(
            RemoteProductoResponse(
                id = 42L, nombre = "Castañas", descripcion = "Tostadas",
                precio = 3200.0, stock = 25, imagenUrl = "castanas.png",
                categoriaId = 1L, categoriaNombre = "Frutos secos", activo = true
            )
        )
        coEvery { productoDao.insertar(any()) } returns 42L

        val vm = crearViewModel()
        advanceUntilIdle()
        vm.nuevoProducto()
        vm.cambiarNombre("Castañas")
        vm.cambiarDescripcion("Tostadas")
        vm.cambiarPrecio("3200")
        vm.cambiarStock("25")
        vm.cambiarFotoUrl("castanas.png")

        // Actuar
        vm.guardarProducto()
        advanceUntilIdle()

        // Verificar
        coVerify(exactly = 1) { productoDao.insertar(match { it.id == 42 && it.nombre == "Castañas" }) }
        vm.uiState.value.mostrarFormulario shouldBe false
        unmockkObject(ApiClient)
    }

    @Test
    fun `guardarProducto nuevoSinBackend insertaEnRoomLocal`() = runTest {
        // Preparar
        mockkObject(ApiClient)
        val serviceMock = mockk<ProductApiService>()
        every { ApiClient.productService } returns serviceMock
        coEvery { serviceMock.crearProducto(any()) } throws RuntimeException("Sin red")
        coEvery { productoDao.insertar(any()) } returns 15L

        val vm = crearViewModel()
        advanceUntilIdle()
        vm.nuevoProducto()
        vm.cambiarNombre("Pasas")
        vm.cambiarDescripcion("Sin pepa")
        vm.cambiarPrecio("1100")
        vm.cambiarStock("12")

        // Actuar
        vm.guardarProducto()
        advanceUntilIdle()

        // Verificar
        coVerify(exactly = 1) { productoDao.insertar(match { it.id == 0 && it.nombre == "Pasas" }) }
        vm.uiState.value.mostrarFormulario shouldBe false
        unmockkObject(ApiClient)
    }

    @Test
    fun `guardarProductoYCambiarEstado conExcepcionEnDao muestranError`() = runTest {
        // Preparar
        val p = ProductoEntity(
            id = 7, nombre = "Mix", descripcion = "Desc",
            fotoUrl = "", precio = 2000.0, stock = 10, categoria = "Semillas", activo = true
        )
        coEvery { productoDao.actualizar(any()) } throws RuntimeException("Fallo Room")
        val vm = crearViewModel()
        advanceUntilIdle()
        vm.editarProducto(p)

        // Actuar 1: error al guardar
        vm.guardarProducto()
        advanceUntilIdle()
        vm.uiState.value.error shouldContain "No se pudo guardar el producto"
        vm.uiState.value.guardando shouldBe false

        // Actuar 2: error al cambiar estado
        vm.cambiarEstado(p)
        advanceUntilIdle()
        vm.uiState.value.error shouldBe "No se pudo cambiar el estado del producto."
    }
}
