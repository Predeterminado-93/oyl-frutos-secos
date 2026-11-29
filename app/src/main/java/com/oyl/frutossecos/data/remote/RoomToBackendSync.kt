package com.OYL.frutossecos.data.remote

import android.content.Context
import android.util.Log
import com.OYL.frutossecos.data.local.db.AppDatabase
import com.OYL.frutossecos.data.remote.dto.RemoteCategoriaCreateRequest
import com.OYL.frutossecos.data.remote.dto.RemoteDetalleVentaRequest
import com.OYL.frutossecos.data.remote.dto.RemoteProductoCreateRequest
import com.OYL.frutossecos.data.remote.dto.RemoteProductoResponse
import com.OYL.frutossecos.data.remote.dto.RemoteRegistroRequest
import com.OYL.frutossecos.data.remote.dto.RemoteUsuarioResponse
import com.OYL.frutossecos.data.remote.dto.RemoteVentaRequest
import com.OYL.frutossecos.data.remote.dto.RemoteVentaResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Sincroniza hacia PostgreSQL (vía API Gateway) toda la información almacenada en Room
 * que aún no exista en la base de datos remota: usuarios, categorías, productos y pedidos.
 */
object RoomToBackendSync {

    private const val TAG = "RoomToBackendSync"

    @Volatile
    private var ejecutando = false

    suspend fun sincronizarTodo(context: Context) = withContext(Dispatchers.IO) {
        if (ejecutando) return@withContext
        ejecutando = true
        try {
            val db = AppDatabase.getDatabase(context)
            Log.i(TAG, "[OYL-SYNC] Iniciando sincronización de Room hacia PostgreSQL...")

            val usuariosRemotos = sincronizarUsuarios(db)
            if (usuariosRemotos == null) {
                Log.w(TAG, "[OYL-SYNC] Backend no disponible; se reintentará en el próximo inicio.")
                return@withContext
            }

            val productosRemotos = sincronizarCategoriasYProductos(db)
            sincronizarPedidos(db, usuariosRemotos, productosRemotos)

            Log.i(TAG, "[OYL-SYNC] Sincronización de Room hacia PostgreSQL finalizada.")
        } catch (e: Exception) {
            Log.w(TAG, "[OYL-SYNC] Error al sincronizar Room con backend: ${e.message}")
        } finally {
            ejecutando = false
        }
    }

    private suspend fun sincronizarUsuarios(db: AppDatabase): Map<String, RemoteUsuarioResponse>? {
        val resp = try {
            ApiClient.authService.listarUsuarios()
        } catch (e: Exception) {
            Log.w(TAG, "[OYL-SYNC] Sin conexión con ms-usuarios: ${e.message}")
            return null
        }

        if (!resp.isSuccessful || resp.body() == null) {
            Log.w(TAG, "[OYL-SYNC] No se pudo listar usuarios remotos (${resp.code()}).")
            return null
        }

        val mapaRemoto = resp.body()!!
            .associateBy { it.email.trim().lowercase() }
            .toMutableMap()

        val usuariosLocales = db.usuarioDao().todosLosUsuarios().first()
        for (u in usuariosLocales) {
            val emailKey = u.email.trim().lowercase()
            if (emailKey.isBlank() || mapaRemoto.containsKey(emailKey)) continue

            val partes = u.nombre.trim().split(" ", limit = 2)
            val primerNombre = partes[0].ifBlank { "Usuario" }.let { if (it.length < 2) "${it}_" else it }
            val apellido = if (partes.size > 1 && partes[1].trim().length >= 2) {
                partes[1].trim()
            } else {
                primerNombre
            }
            val passwordValida = if (u.password.length >= 4) u.password else u.password.padEnd(4, '0')

            try {
                val regResp = ApiClient.authService.register(
                    RemoteRegistroRequest(
                        nombre = primerNombre,
                        apellido = apellido,
                        email = u.email.trim(),
                        password = passwordValida,
                        telefono = u.telefono.ifBlank { null },
                        direccion = u.direccion.ifBlank { null }
                    )
                )
                if (regResp.isSuccessful && regResp.body() != null) {
                    val creado = regResp.body()!!
                    mapaRemoto[emailKey] = creado
                    Log.i(TAG, "[OYL-SYNC] Usuario '${u.nombre}' (${u.email}) guardado en PostgreSQL (ID: ${creado.id}).")
                } else {
                    Log.w(TAG, "[OYL-SYNC] No se pudo subir usuario '${u.email}' (${regResp.code()}).")
                }
            } catch (e: Exception) {
                Log.w(TAG, "[OYL-SYNC] Error subiendo usuario '${u.email}': ${e.message}")
            }
        }
        return mapaRemoto
    }

    private suspend fun sincronizarCategoriasYProductos(db: AppDatabase): Map<String, RemoteProductoResponse> {
        val catMapa = mutableMapOf<String, Long>()
        val prodMapa = mutableMapOf<String, RemoteProductoResponse>()

        try {
            val catResp = ApiClient.productService.listarCategorias()
            if (catResp.isSuccessful && catResp.body() != null) {
                catResp.body()!!.forEach { catMapa[it.nombre.trim().lowercase()] = it.id }
            }

            val productosLocales = db.productoDao().todos().first()
            val categoriasNecesarias = productosLocales
                .map { it.categoria.trim().ifBlank { "Frutos secos" } }
                .distinct()

            for (catNombre in categoriasNecesarias) {
                val key = catNombre.lowercase()
                if (!catMapa.containsKey(key)) {
                    val crearCatResp = ApiClient.productService.crearCategoria(
                        RemoteCategoriaCreateRequest(
                            nombre = catNombre,
                            descripcion = "Categoría $catNombre"
                        )
                    )
                    if (crearCatResp.isSuccessful && crearCatResp.body() != null) {
                        val catCreada = crearCatResp.body()!!
                        catMapa[key] = catCreada.id
                        Log.i(TAG, "[OYL-SYNC] Categoría '$catNombre' creada en PostgreSQL (ID: ${catCreada.id}).")
                    }
                }
            }

            val prodResp = ApiClient.productService.listarProductos()
            if (prodResp.isSuccessful && prodResp.body() != null) {
                prodResp.body()!!.forEach { prodMapa[it.nombre.trim().lowercase()] = it }
            }

            for (p in productosLocales) {
                val key = p.nombre.trim().lowercase()
                if (key.isBlank() || prodMapa.containsKey(key)) continue

                val categoriaId = catMapa[p.categoria.trim().lowercase()]
                    ?: catMapa.values.firstOrNull()
                    ?: 1L

                val crearProdResp = ApiClient.productService.crearProducto(
                    RemoteProductoCreateRequest(
                        nombre = p.nombre.trim(),
                        descripcion = p.descripcion.ifBlank { p.nombre },
                        precio = p.precio,
                        stock = p.stock.coerceAtLeast(0),
                        imagenUrl = p.fotoUrl.ifBlank { null },
                        categoriaId = categoriaId
                    )
                )
                if (crearProdResp.isSuccessful && crearProdResp.body() != null) {
                    val creado = crearProdResp.body()!!
                    prodMapa[key] = creado
                    Log.i(TAG, "[OYL-SYNC] Producto '${p.nombre}' guardado en PostgreSQL (ID: ${creado.id}).")
                } else {
                    Log.w(TAG, "[OYL-SYNC] No se pudo subir producto '${p.nombre}' (${crearProdResp.code()}).")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "[OYL-SYNC] Error sincronizando productos: ${e.message}")
        }

        return prodMapa
    }

    private suspend fun sincronizarPedidos(
        db: AppDatabase,
        usuariosRemotos: Map<String, RemoteUsuarioResponse>,
        productosRemotos: Map<String, RemoteProductoResponse>
    ) {
        val productoFallback = productosRemotos.values.firstOrNull() ?: return
        val usuarioFallback = usuariosRemotos.values.firstOrNull() ?: return

        val usuariosLocalesPorId = db.usuarioDao().todosLosUsuarios().first().associateBy { it.id }
        val pedidosLocales = db.pedidoDao().todosLosPedidos().first()
        val ventasCachePorUsuario = mutableMapOf<Long, List<RemoteVentaResponse>>()

        for (pedido in pedidosLocales) {
            try {
                val usuarioLocal = usuariosLocalesPorId[pedido.usuarioId]
                val usuarioRemoto = usuarioLocal?.email?.trim()?.lowercase()?.let { usuariosRemotos[it] }
                    ?: usuarioFallback

                val ventasExistentes = ventasCachePorUsuario.getOrPut(usuarioRemoto.id) {
                    val vResp = ApiClient.orderService.listarVentasPorUsuario(usuarioRemoto.id)
                    if (vResp.isSuccessful && vResp.body() != null) vResp.body()!! else emptyList()
                }

                val yaExiste = ventasExistentes.any {
                    abs(it.total - pedido.total) < 0.01 &&
                        (it.direccionEntrega ?: "") == pedido.puntoRetiroNombre
                }
                if (yaExiste) continue

                val metodoPago = if (pedido.metodoEntrega == "DESPACHO") "TRANSFERENCIA" else "EFECTIVO"
                val productoCoincidente = productosRemotos.values.firstOrNull {
                    pedido.itemsResumen.contains(it.nombre, ignoreCase = true)
                } ?: productoFallback

                val ventaResp = ApiClient.orderService.crearVenta(
                    RemoteVentaRequest(
                        usuarioId = usuarioRemoto.id,
                        metodoPago = metodoPago,
                        direccionEntrega = pedido.puntoRetiroNombre,
                        detalles = listOf(
                            RemoteDetalleVentaRequest(
                                productoId = productoCoincidente.id,
                                nombreProducto = pedido.itemsResumen.take(120).ifBlank { productoCoincidente.nombre },
                                precioUnitario = pedido.total,
                                cantidad = 1
                            )
                        )
                    )
                )
                if (ventaResp.isSuccessful && ventaResp.body() != null) {
                    val creada = ventaResp.body()!!
                    ventasCachePorUsuario[usuarioRemoto.id] = ventasExistentes + creada
                    Log.i(TAG, "[OYL-SYNC] Pedido local #${pedido.id} guardado en PostgreSQL como venta ID ${creada.id}.")
                } else {
                    Log.w(TAG, "[OYL-SYNC] No se pudo subir pedido #${pedido.id} (${ventaResp.code()}).")
                }
            } catch (e: Exception) {
                Log.w(TAG, "[OYL-SYNC] Error subiendo pedido #${pedido.id}: ${e.message}")
            }
        }
    }
}
