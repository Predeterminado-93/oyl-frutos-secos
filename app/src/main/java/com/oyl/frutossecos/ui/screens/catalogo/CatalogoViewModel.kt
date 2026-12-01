package com.OYL.frutossecos.ui.screens.catalogo

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.OYL.frutossecos.data.local.db.AppDatabase
import com.OYL.frutossecos.data.local.entities.ProductoEntity
import com.OYL.frutossecos.data.repository.CarritoRepository
import com.OYL.frutossecos.data.repository.ProductoRepository
import com.OYL.frutossecos.data.repository.UsuarioRepository
import com.OYL.frutossecos.ui.util.AvisoUi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CatalogoUiState(
    val productos: List<ProductoEntity> = emptyList(),
    val busqueda: String = "",
    val categoriaSeleccionada: String = "Todos",
    val esAdmin: Boolean = false,
    val isLoading: Boolean = true,
    val aviso: AvisoUi? = null
)

class CatalogoViewModel @JvmOverloads constructor(
    application: Application,
    private val productoRepository: ProductoRepository = run {
        val db = AppDatabase.getDatabase(application)
        ProductoRepository(db.productoDao())
    },
    private val usuarioRepository: UsuarioRepository = run {
        val db = AppDatabase.getDatabase(application)
        UsuarioRepository(db.usuarioDao())
    },
    private val carritoRepository: CarritoRepository = run {
        val db = AppDatabase.getDatabase(application)
        CarritoRepository(db.carritoDao(), db.productoDao())
    }
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CatalogoUiState())
    val uiState: StateFlow<CatalogoUiState> = _uiState.asStateFlow()

    init {
        cargarUsuario()
        sincronizarYMostrar()
    }

    private fun cargarUsuario() {
        viewModelScope.launch {
            usuarioRepository.obtenerUsuarioActivoFlow().collect { usuario ->
                _uiState.update { it.copy(esAdmin = usuario?.rol == "ADMIN") }
            }
        }
    }

    /** Primero sincroniza desde el backend (sin bloquear la UI) y luego
     *  observa Room — así el catálogo se actualiza en tiempo real. */
    private fun sincronizarYMostrar() {
        viewModelScope.launch {
            // Sincronización en background (no bloquea la colección del Flow)
            productoRepository.sincronizarDesdeBackend()
        }
        viewModelScope.launch {
            productoRepository.todosActivos().collect { lista ->
                _uiState.update { it.copy(productos = lista, isLoading = false) }
            }
        }
    }

    fun refrescar() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            productoRepository.sincronizarDesdeBackend()
        }
    }

    fun onBusquedaChanged(texto: String) = _uiState.update { it.copy(busqueda = texto) }

    fun seleccionarCategoria(categoria: String) =
        _uiState.update { it.copy(categoriaSeleccionada = categoria) }

    fun agregarAlCarrito(producto: ProductoEntity) {
        viewModelScope.launch {
            val usuario = usuarioRepository.obtenerUsuarioActivo()
            if (usuario == null) {
                avisar("Inicia sesión para agregar productos al carrito.")
                return@launch
            }
            carritoRepository.agregar(usuario.id, producto, 1).fold(
                onSuccess = { avisar("${producto.nombre} agregado al carrito", exito = true) },
                onFailure = { avisar(it.message ?: "No se pudo agregar el producto.") }
            )
        }
    }

    fun avisoMostrado() = _uiState.update { it.copy(aviso = null) }

    private fun avisar(texto: String, exito: Boolean = false) {
        _uiState.update { it.copy(aviso = AvisoUi(texto, exito)) }
    }
}
