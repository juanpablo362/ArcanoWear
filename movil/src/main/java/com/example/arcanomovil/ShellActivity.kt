package com.example.arcanomovil

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.arcanomovil.data.ActualizarUsuarioResult
import com.example.arcanomovil.data.AdminApiClient
import com.example.arcanomovil.data.ApiClient
import com.example.arcanomovil.data.CambiarEstadoMesaResult
import com.example.arcanomovil.data.CrearMesaResult
import com.example.arcanomovil.data.CrearUsuarioResult
import com.example.arcanomovil.data.EstadoMesa
import com.example.arcanomovil.data.EstadoOrdenPhone
import com.example.arcanomovil.data.HistorialApiClient
import com.example.arcanomovil.data.HistorialPedidoResponseDto
import com.example.arcanomovil.data.HistorialResult
import com.example.arcanomovil.data.LineaOrden
import com.example.arcanomovil.data.MesasApiClient
import com.example.arcanomovil.data.MesasResult
import com.example.arcanomovil.data.MetodoPago
import com.example.arcanomovil.data.MockOrdenesRepository
import com.example.arcanomovil.data.MockProductosRepository
import com.example.arcanomovil.data.OrdenPhone
import com.example.arcanomovil.data.ToggleUsuarioResult
import com.example.arcanomovil.data.Usuario
import com.example.arcanomovil.data.UsuariosResult
import com.example.arcanomovil.data.CerrarMesaDto
import com.example.arcanomovil.data.CuentaMesaDto
import com.example.arcanomovil.data.MesaCobroPendienteDto
import com.example.arcanomovil.data.MesaDto
import com.example.arcanomovil.data.OrdenSalonCrearDto
import com.example.arcanomovil.data.OrdenSalonLineaCrearDto
import com.example.arcanomovil.data.OrdenSalonEstadoDto
import com.example.arcanomovil.data.OrdenSalonGestionDto
import com.example.arcanomovil.data.ProductoDto
import com.example.arcanomovil.data.ProductoMenu
import com.example.arcanomovil.data.Rol
import com.example.arcanomovil.data.SessionRepository
import com.google.android.material.bottomnavigation.BottomNavigationView
import coil.load
import kotlinx.coroutines.launch

class ShellActivity : AppCompatActivity() {

    private lateinit var contentContainer: FrameLayout
    private lateinit var bottomNav: BottomNavigationView

    private lateinit var nombre: String
    private lateinit var correo: String
    private lateinit var rol: Rol

    private var editingUserId: String? = null
    private var filtroGestion: EstadoOrdenPhone? = null
    private var mesaSeleccionadaId: Int? = null
    private val cantidadesMenu = mutableMapOf<Int, Int>()
    private var mesaCobroId: Int? = null
    private var metodoPago: MetodoPago = MetodoPago.Tarjeta
    private var mesasApiCache: List<MesaDto> = emptyList()
    private var productosApiCache: List<ProductoDto> = emptyList()
    private var mesasCobroCache: List<MesaCobroPendienteDto> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_shell)

        nombre = intent.getStringExtra(SessionExtras.NOMBRE).orEmpty()
        correo = intent.getStringExtra(SessionExtras.CORREO).orEmpty()
        rol = runCatching {
            Rol.valueOf(intent.getStringExtra(SessionExtras.ROL).orEmpty())
        }.getOrElse {
            finish()
            return
        }

        contentContainer = findViewById(R.id.contentContainer)
        bottomNav = findViewById(R.id.bottomNav)

        when (rol) {
            Rol.Administrador -> {
                bottomNav.menu.clear()
                bottomNav.inflateMenu(R.menu.menu_bottom_nav_admin)
            }
            Rol.Operador -> {
                bottomNav.menu.clear()
                bottomNav.inflateMenu(R.menu.menu_bottom_nav_operador)
            }
            Rol.Despachador -> {
                bottomNav.menu.clear()
                bottomNav.inflateMenu(R.menu.menu_bottom_nav_despachador)
            }
        }

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_usuarios -> {
                    showUsuarios()
                    true
                }
                R.id.nav_mesas -> {
                    showMesas()
                    true
                }
                R.id.nav_ordenes -> {
                    showOrdenesPorRol()
                    true
                }
                R.id.nav_cobrar -> {
                    showCierreMesa()
                    true
                }
                R.id.nav_historial -> {
                    showHistorial()
                    true
                }
                R.id.nav_cuenta -> {
                    showCuenta()
                    true
                }
                else -> false
            }
        }

        bottomNav.selectedItemId = when (rol) {
            Rol.Administrador -> R.id.nav_usuarios
            Rol.Operador, Rol.Despachador -> R.id.nav_ordenes
        }
    }

    private fun bindHeader(root: View, title: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
        val header = root.findViewById<View>(R.id.header)
        header.findViewById<TextView>(R.id.tvScreenTitle).text = title
        val action = header.findViewById<TextView>(R.id.btnHeaderAction)
        if (actionText != null && onAction != null) {
            action.visibility = View.VISIBLE
            action.text = actionText
            action.setOnClickListener { onAction() }
        } else {
            action.visibility = View.GONE
        }
    }

    // ================================================================
    // USUARIOS Y MESAS
    // ================================================================
    private fun showUsuarios() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_usuarios, contentContainer, false)
        bindHeader(view, getString(R.string.titulo_usuarios), getString(R.string.btn_nuevo)) {
            showUsuarioForm(null)
        }
        val lista = view.findViewById<LinearLayout>(R.id.listaUsuarios)
        contentContainer.addView(view)

        val token = SessionRepository.accessToken
        if (token.isNullOrBlank()) {
            Toast.makeText(this, "No se encontró la sesión.", Toast.LENGTH_SHORT).show()
            return
        }

        AdminApiClient.listarUsuariosAsync(token) { result ->
            runOnUiThread {
                lista.removeAllViews()
                when (result) {
                    is UsuariosResult.Ok -> {
                        if (result.usuarios.isEmpty()) {
                            Toast.makeText(this, "No hay usuarios registrados.", Toast.LENGTH_SHORT).show()
                        } else {
                            for (usuario in result.usuarios) {
                                lista.addView(buildUsuarioItem(usuario))
                            }
                        }
                    }
                    is UsuariosResult.Error -> Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun buildUsuarioItem(usuario: Usuario): View {
        val item = layoutInflater.inflate(R.layout.item_usuario, contentContainer, false)
        item.findViewById<TextView>(R.id.tvAvatar).text = usuario.iniciales()
        item.findViewById<TextView>(R.id.tvNombre).text = usuario.nombre
        item.findViewById<TextView>(R.id.tvCorreo).text = usuario.correo
        val tvRol = item.findViewById<TextView>(R.id.tvRol)
        when (usuario.rol) {
            Rol.Administrador -> {
                tvRol.text = getString(R.string.rol_admin)
                tvRol.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_admin_fg))
                tvRol.setBackgroundResource(R.drawable.bg_chip_admin)
            }
            Rol.Despachador -> {
                tvRol.text = getString(R.string.rol_despachador)
                tvRol.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_desp_fg))
                tvRol.setBackgroundResource(R.drawable.bg_chip_desp)
            }
            Rol.Operador -> {
                tvRol.text = getString(R.string.rol_operador)
                tvRol.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_op_fg))
                tvRol.setBackgroundResource(R.drawable.bg_chip_op)
            }
        }

        val tvEstado = item.findViewById<TextView>(R.id.tvEstado)
        val dot = item.findViewById<View>(R.id.dotEstado)
        if (usuario.activo) {
            tvEstado.text = getString(R.string.estado_activo)
            tvEstado.setTextColor(ContextCompat.getColor(this, R.color.arcano_status_green))
            dot.setBackgroundResource(R.drawable.bg_dot_green)
        } else {
            tvEstado.text = getString(R.string.estado_inactivo)
            tvEstado.setTextColor(ContextCompat.getColor(this, R.color.arcano_status_inactive))
            dot.setBackgroundResource(R.drawable.bg_dot_red)
        }

        item.findViewById<TextView>(R.id.btnEditar).setOnClickListener {
            showUsuarioForm(usuario)
        }
        return item
    }

    private fun showUsuarioForm(existente: Usuario?) {
        editingUserId = existente?.id
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_usuario_form, contentContainer, false)
        val tvTitulo = view.findViewById<TextView>(R.id.tvFormTitulo)
        val etNombre = view.findViewById<EditText>(R.id.etNombre)
        val etCorreo = view.findViewById<EditText>(R.id.etCorreo)
        val etPassword = view.findViewById<EditText>(R.id.etPassword)
        val spRol = view.findViewById<Spinner>(R.id.spRol)
        val btnToggle = view.findViewById<TextView>(R.id.btnToggleActivo)
        val btnGuardar = view.findViewById<TextView>(R.id.btnGuardar)
        val btnCancelar = view.findViewById<TextView>(R.id.btnCancelarForm)

        val roles = listOf(
            getString(R.string.rol_admin),
            getString(R.string.rol_despachador),
            getString(R.string.rol_operador)
        )
        spRol.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, roles)

        if (existente != null) {
            tvTitulo.text = getString(R.string.titulo_editar_usuario)
            etNombre.setText(existente.nombre)
            etCorreo.setText(existente.correo)
            etPassword.setText("")
            etPassword.hint = "Nueva contraseña (opcional)"
            spRol.setSelection(
                when (existente.rol) {
                    Rol.Administrador -> 0
                    Rol.Despachador -> 1
                    Rol.Operador -> 2
                }
            )
            btnToggle.visibility = View.VISIBLE
            btnToggle.text = if (existente.activo) getString(R.string.desactivar) else getString(R.string.activar)
            btnToggle.setOnClickListener {
                val token = SessionRepository.accessToken
                if (token.isNullOrBlank()) {
                    Toast.makeText(this, "No se encontró la sesión.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                btnToggle.isEnabled = false
                AdminApiClient.toggleUsuarioAsync(token, existente.id) { result ->
                    runOnUiThread {
                        when (result) {
                            is ToggleUsuarioResult.Ok -> {
                                Toast.makeText(this, "Estado del usuario actualizado", Toast.LENGTH_SHORT).show()
                                showUsuarios()
                            }
                            is ToggleUsuarioResult.Error -> {
                                btnToggle.isEnabled = true
                                Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        } else {
            tvTitulo.text = getString(R.string.titulo_nuevo_usuario)
            etPassword.hint = getString(R.string.hint_password)
        }

        btnGuardar.setOnClickListener {
            val nombreVal = etNombre.text.toString().trim()
            val correoVal = etCorreo.text.toString().trim()
            val passVal = etPassword.text.toString()

            if (nombreVal.isEmpty()) {
                etNombre.error = "Ingresa el nombre"
                etNombre.requestFocus()
                return@setOnClickListener
            }
            if (correoVal.isEmpty()) {
                etCorreo.error = "Ingresa el correo"
                etCorreo.requestFocus()
                return@setOnClickListener
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(correoVal).matches()) {
                etCorreo.error = "Ingresa un correo válido"
                etCorreo.requestFocus()
                return@setOnClickListener
            }

            val rolSel = when (spRol.selectedItemPosition) {
                0 -> Rol.Administrador
                1 -> Rol.Despachador
                else -> Rol.Operador
            }

            val token = SessionRepository.accessToken
            if (token.isNullOrBlank()) {
                Toast.makeText(this, "No se encontró la sesión.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (existente == null) {
                if (passVal.isEmpty()) {
                    etPassword.error = "Ingresa una contraseña"
                    etPassword.requestFocus()
                    return@setOnClickListener
                }
                if (passVal.length < 8) {
                    etPassword.error = "La contraseña debe tener al menos 8 caracteres"
                    etPassword.requestFocus()
                    return@setOnClickListener
                }
                btnGuardar.isEnabled = false
                AdminApiClient.crearUsuarioAsync(token, nombreVal, correoVal, passVal, rolSel) { result ->
                    runOnUiThread {
                        when (result) {
                            is CrearUsuarioResult.Ok -> {
                                Toast.makeText(this, "Usuario creado correctamente", Toast.LENGTH_SHORT).show()
                                showUsuarios()
                            }
                            is CrearUsuarioResult.Error -> {
                                btnGuardar.isEnabled = true
                                Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
                return@setOnClickListener
            }

            if (passVal.isNotEmpty() && passVal.length < 8) {
                etPassword.error = "La contraseña debe tener al menos 8 caracteres"
                etPassword.requestFocus()
                return@setOnClickListener
            }

            btnGuardar.isEnabled = false
            AdminApiClient.actualizarUsuarioAsync(
                token = token,
                id = existente.id,
                nombre = nombreVal,
                correo = correoVal,
                password = passVal,
                rol = rolSel,
                activo = existente.activo
            ) { result ->
                runOnUiThread {
                    when (result) {
                        is ActualizarUsuarioResult.Ok -> {
                            Toast.makeText(this, "Usuario actualizado correctamente", Toast.LENGTH_SHORT).show()
                            showUsuarios()
                        }
                        is ActualizarUsuarioResult.Error -> {
                            btnGuardar.isEnabled = true
                            Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
        btnCancelar.setOnClickListener { showUsuarios() }
        contentContainer.addView(view)
    }

    private fun showMesas() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_mesas, contentContainer, false)
        val lista = view.findViewById<LinearLayout>(R.id.listaMesas)
        var numerosMesasActuales: List<Int> = emptyList()
        var mesasCargadas = false

        bindHeader(view, getString(R.string.titulo_mesas), getString(R.string.btn_nueva_mesa)) {
            if (!mesasCargadas) {
                Toast.makeText(this, "Espera a que terminen de cargar las mesas.", Toast.LENGTH_SHORT).show()
                return@bindHeader
            }
            val token = SessionRepository.accessToken
            if (token.isNullOrBlank()) {
                Toast.makeText(this, "No se encontró la sesión.", Toast.LENGTH_SHORT).show()
                return@bindHeader
            }
            val siguienteNumero = (numerosMesasActuales.maxOrNull() ?: 0) + 1
            MesasApiClient.crearMesaAsync(token, siguienteNumero) { result ->
                runOnUiThread {
                    when (result) {
                        is CrearMesaResult.Ok -> {
                            Toast.makeText(this, "Mesa $siguienteNumero creada", Toast.LENGTH_SHORT).show()
                            showMesas()
                        }
                        is CrearMesaResult.Error -> Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        contentContainer.addView(view)
        val token = SessionRepository.accessToken
        if (token.isNullOrBlank()) {
            Toast.makeText(this, "No se encontró la sesión.", Toast.LENGTH_SHORT).show()
            return
        }

        MesasApiClient.listarMesasAsync(token) { result ->
            runOnUiThread {
                when (result) {
                    is MesasResult.Ok -> {
                        numerosMesasActuales = result.mesas.map { it.numero }
                        mesasCargadas = true
                        lista.removeAllViews()
                        for (mesa in result.mesas) {
                            val item = layoutInflater.inflate(R.layout.item_mesa, lista, false)
                            item.findViewById<TextView>(R.id.tvMesa).text =
                                getString(R.string.mesa_format, mesa.numero)
                            val tvEstado = item.findViewById<TextView>(R.id.tvEstadoMesa)
                            when (mesa.estado) {
                                EstadoMesa.Disponible -> {
                                    tvEstado.text = getString(R.string.mesa_disponible)
                                    tvEstado.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_op_fg))
                                    tvEstado.setBackgroundResource(R.drawable.bg_chip_op)
                                }
                                EstadoMesa.Ocupada -> {
                                    tvEstado.text = getString(R.string.mesa_ocupada)
                                    tvEstado.setTextColor(ContextCompat.getColor(this, R.color.arcano_amber))
                                    tvEstado.setBackgroundResource(R.drawable.bg_chip_amber)
                                }
                                EstadoMesa.Reservada -> {
                                    tvEstado.text = getString(R.string.mesa_reservada)
                                    tvEstado.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_desp_fg))
                                    tvEstado.setBackgroundResource(R.drawable.bg_chip_desp)
                                }
                            }
                            item.setOnClickListener {
                                val nuevoEstado = when (mesa.estado) {
                                    EstadoMesa.Disponible -> EstadoMesa.Ocupada
                                    EstadoMesa.Ocupada -> EstadoMesa.Reservada
                                    EstadoMesa.Reservada -> EstadoMesa.Disponible
                                }
                                item.isEnabled = false
                                MesasApiClient.cambiarEstadoAsync(token, mesa.id, nuevoEstado) { cambioResult ->
                                    runOnUiThread {
                                        when (cambioResult) {
                                            is CambiarEstadoMesaResult.Ok -> showMesas()
                                            is CambiarEstadoMesaResult.Error -> {
                                                item.isEnabled = true
                                                Toast.makeText(this, cambioResult.mensaje, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                }
                            }
                            lista.addView(item)
                        }
                        if (result.mesas.isEmpty()) {
                            Toast.makeText(this, "No hay mesas registradas.", Toast.LENGTH_SHORT).show()
                        }
                    }
                    is MesasResult.Error -> Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // ================================================================
    // NAVEGACIÓN DE ÓRDENES
    // ================================================================
    private fun showOrdenesPorRol() {
        when (rol) {
            Rol.Operador -> showNuevaOrden()
            Rol.Despachador -> showGestionOrdenes()
            Rol.Administrador -> showHistorial()
        }
    }

    private fun showNuevaOrden() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_nueva_orden, contentContainer, false)
        val chips = view.findViewById<LinearLayout>(R.id.listaMesasChips)
        val tvSinMesas = view.findViewById<TextView>(R.id.tvSinMesas)
        val listaProductos = view.findViewById<LinearLayout>(R.id.listaProductosMenu)
        val tvTotal = view.findViewById<TextView>(R.id.tvTotalOrden)
        val btnRegistrar = view.findViewById<TextView>(R.id.btnRegistrarOrden)
        val btnFiltro = view.findViewById<TextView>(R.id.btnFiltroCategoria)
        var categoriaFiltro: String? = null

        fun mesasOrdenables() = mesasApiCache.filter {
            val e = it.estado.trim().lowercase()
            e == "disponible" || e == "ocupada" || e == "reservada"
        }

        fun actualizarTotal() {
            val total = productosApiCache.sumOf { p ->
                (cantidadesMenu[p.id] ?: 0) * p.precio
            }
            tvTotal.text = getString(R.string.total_valor, getString(R.string.precio_format, total))
        }

        fun pintarChips() {
            val disponibles = mesasOrdenables()
            chips.removeAllViews()
            if (disponibles.isEmpty()) {
                tvSinMesas.visibility = View.VISIBLE
                mesaSeleccionadaId = null
                return
            }
            tvSinMesas.visibility = View.GONE
            if (mesaSeleccionadaId == null || disponibles.none { it.idMesa == mesaSeleccionadaId }) {
                mesaSeleccionadaId = disponibles.first().idMesa
            }
            for (mesa in disponibles) {
                val chip = layoutInflater.inflate(R.layout.item_mesa_chip, chips, false) as TextView
                chip.text = getString(R.string.mesa_format, mesa.numero)
                val selected = mesa.idMesa == mesaSeleccionadaId
                chip.setBackgroundResource(
                    if (selected) R.drawable.bg_chip_mesa_selected else R.drawable.bg_chip_mesa
                )
                chip.setTextColor(
                    ContextCompat.getColor(
                        this,
                        if (selected) R.color.arcano_red else R.color.arcano_text
                    )
                )
                chip.setOnClickListener {
                    mesaSeleccionadaId = mesa.idMesa
                    pintarChips()
                }
                chips.addView(chip)
            }
        }

        fun productosFiltrados(): List<ProductoDto> {
            val filtro = categoriaFiltro
            if (filtro.isNullOrBlank()) return productosApiCache
            return productosApiCache.filter {
                it.categoriaNombre.orEmpty().trim().equals(filtro, ignoreCase = true)
            }
        }

        fun renderProductosApi() {
            listaProductos.removeAllViews()
            for (producto in productosFiltrados()) {
                listaProductos.addView(buildProductoMenuItemApi(producto, listaProductos) { actualizarTotal() })
            }
            actualizarTotal()
        }

        btnFiltro.setOnClickListener {
            val popup = PopupMenu(this, btnFiltro)
            popup.menu.add(0, 0, 0, getString(R.string.filtro_todas))
            val categorias = productosApiCache
                .mapNotNull { it.categoriaNombre?.trim()?.takeIf { nombre -> nombre.isNotEmpty() } }
                .distinct()
                .sorted()
            categorias.forEachIndexed { index, categoria ->
                popup.menu.add(0, index + 1, index + 1, categoria)
            }
            popup.setOnMenuItemClickListener { item ->
                categoriaFiltro = if (item.itemId == 0) null else item.title?.toString()
                btnFiltro.text = categoriaFiltro ?: getString(R.string.filtro_todas)
                renderProductosApi()
                true
            }
            popup.show()
        }

        btnRegistrar.setOnClickListener {
            val mesaId = mesaSeleccionadaId
            val lineas = productosApiCache.mapNotNull { p ->
                val qty = cantidadesMenu[p.id] ?: 0
                if (qty > 0) OrdenSalonLineaCrearDto(p.id, qty) else null
            }
            if (mesaId == null || lineas.isEmpty()) {
                Toast.makeText(this, R.string.elige_mesa_productos, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnRegistrar.isEnabled = false
            lifecycleScope.launch {
                try {
                    val response = ApiClient.apiService.crearOrdenSalon(
                        OrdenSalonCrearDto(mesaId, lineas)
                    )
                    if (response.isSuccessful) {
                        cantidadesMenu.clear()
                        mesaSeleccionadaId = null
                        Toast.makeText(this@ShellActivity, R.string.orden_registrada, Toast.LENGTH_SHORT).show()
                        showNuevaOrden()
                    } else {
                        Toast.makeText(this@ShellActivity, "No se pudo registrar la orden", Toast.LENGTH_SHORT).show()
                        btnRegistrar.isEnabled = true
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@ShellActivity, "Error de conexión", Toast.LENGTH_SHORT).show()
                    btnRegistrar.isEnabled = true
                }
            }
        }

        contentContainer.addView(view)

        lifecycleScope.launch {
            try {
                val mesasResp = ApiClient.apiService.listarMesas()
                val productosResp = ApiClient.apiService.listarProductos()
                if (mesasResp.isSuccessful && mesasResp.body() != null) {
                    mesasApiCache = mesasResp.body()!!
                    pintarChips()
                } else {
                    tvSinMesas.visibility = View.VISIBLE
                    Toast.makeText(this@ShellActivity, "Error al cargar mesas", Toast.LENGTH_SHORT).show()
                }
                if (productosResp.isSuccessful && productosResp.body() != null) {
                    productosApiCache = productosResp.body()!!
                    renderProductosApi()
                } else {
                    Toast.makeText(this@ShellActivity, "Error al cargar productos", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ShellActivity, "Error conectando con la API", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun buildProductoMenuItemApi(
        producto: ProductoDto,
        parent: LinearLayout,
        onChange: () -> Unit
    ): View {
        val item = layoutInflater.inflate(R.layout.item_producto_menu, parent, false)
        item.findViewById<TextView>(R.id.tvNombreProducto).text = producto.nombre
        item.findViewById<TextView>(R.id.tvPrecioProducto).text = getString(R.string.precio_format, producto.precio)
        val imgProducto = item.findViewById<ImageView>(R.id.imgProducto)
        val imagenUrl = producto.imagenURL
        if (imagenUrl.isNullOrBlank()) {
            imgProducto.setImageDrawable(null)
        } else {
            imgProducto.load(imagenUrl) {
                placeholder(R.drawable.bg_icon_circle)
                error(R.drawable.bg_icon_circle)
                crossfade(true)
            }
        }
        val tvCantidad = item.findViewById<TextView>(R.id.tvCantidad)
        fun sync() { tvCantidad.text = (cantidadesMenu[producto.id] ?: 0).toString() }
        sync()
        item.findViewById<TextView>(R.id.btnMas).setOnClickListener {
            cantidadesMenu[producto.id] = (cantidadesMenu[producto.id] ?: 0) + 1
            sync(); onChange()
        }
        item.findViewById<TextView>(R.id.btnMenos).setOnClickListener {
            val actual = cantidadesMenu[producto.id] ?: 0
            cantidadesMenu[producto.id] = (actual - 1).coerceAtLeast(0)
            sync(); onChange()
        }
        return item
    }

    private fun buildProductoMenuItem(
        producto: ProductoMenu,
        parent: LinearLayout,
        onChange: () -> Unit
    ): View {
        val item = layoutInflater.inflate(R.layout.item_producto_menu, parent, false)
        item.findViewById<TextView>(R.id.tvNombreProducto).text = producto.nombre
        item.findViewById<TextView>(R.id.tvPrecioProducto).text = getString(R.string.precio_format, producto.precio)
        val idKey = producto.id.toIntOrNull() ?: producto.id.hashCode()
        val tvCantidad = item.findViewById<TextView>(R.id.tvCantidad)
        fun sync() { tvCantidad.text = (cantidadesMenu[idKey] ?: 0).toString() }
        sync()
        item.findViewById<TextView>(R.id.btnMas).setOnClickListener {
            cantidadesMenu[idKey] = (cantidadesMenu[idKey] ?: 0) + 1
            sync(); onChange()
        }
        item.findViewById<TextView>(R.id.btnMenos).setOnClickListener {
            val actual = cantidadesMenu[idKey] ?: 0
            cantidadesMenu[idKey] = (actual - 1).coerceAtLeast(0)
            sync(); onChange()
        }
        return item
    }

    // ================================================================
    // INTEGRACIÓN API AZURE (.NET) - GESTIÓN DESPACHADOR
    // ================================================================
    private fun showGestionOrdenes() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_gestion_ordenes, contentContainer, false)
        val filtros = view.findViewById<LinearLayout>(R.id.filtrosEstado)
        val lista = view.findViewById<LinearLayout>(R.id.listaGestion)
        val vacio = view.findViewById<TextView>(R.id.tvVacioGestion)

        data class FiltroUi(val label: String, val estado: EstadoOrdenPhone?)
        val opciones = listOf(
            FiltroUi(getString(R.string.filtro_todas), null),
            FiltroUi(getString(R.string.estado_pendiente), EstadoOrdenPhone.Pendiente),
            FiltroUi(getString(R.string.estado_en_preparacion), EstadoOrdenPhone.EnPreparacion),
            FiltroUi(getString(R.string.estado_listo), EstadoOrdenPhone.Listo)
        )

        fun pintarFiltros() {
            filtros.removeAllViews()
            for (op in opciones) {
                val chip = layoutInflater.inflate(R.layout.item_filtro_chip, filtros, false) as TextView
                chip.text = op.label
                val active = filtroGestion == op.estado
                chip.setBackgroundResource(
                    if (active) R.drawable.bg_filter_active else R.drawable.bg_filter_inactive
                )
                chip.setTextColor(
                    ContextCompat.getColor(this, if (active) R.color.white else R.color.arcano_muted)
                )
                chip.setOnClickListener {
                    filtroGestion = op.estado
                    showGestionOrdenes()
                }
                filtros.addView(chip)
            }
        }

        fun pintarListaApi() {
            lista.removeAllViews()
            lifecycleScope.launch {
                try {
                    val response = ApiClient.apiService.obtenerOrdenesActivasSalon()
                    if (response.isSuccessful && response.body() != null) {
                        var items = response.body()!!

                        // Aplicar el filtro visual seleccionado por el despachador
                        if (filtroGestion != null) {
                            val estadoFiltroStr = when (filtroGestion) {
                                EstadoOrdenPhone.Pendiente -> "Pendiente"
                                EstadoOrdenPhone.EnPreparacion -> "En preparacion"
                                EstadoOrdenPhone.Listo -> "Listo"
                                else -> ""
                            }
                            items = items.filter {
                                normalizarEstadoApi(it.estado) == normalizarEstadoApi(estadoFiltroStr)
                            }
                        }

                        vacio.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                        for (orden in items) {
                            lista.addView(buildGestionItemApi(orden, lista))
                        }
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@ShellActivity, "Error conectando con la API", Toast.LENGTH_SHORT).show()
                }
            }
        }

        pintarFiltros()
        pintarListaApi()
        contentContainer.addView(view)
    }

    private fun buildGestionItemApi(dto: OrdenSalonGestionDto, parent: LinearLayout): View {
        val item = layoutInflater.inflate(R.layout.item_orden_gestion, parent, false)
        val mesaNum = dto.numeroMesa ?: dto.idPedido

        item.findViewById<TextView>(R.id.tvMesaNum).text = mesaNum.toString()
        item.findViewById<TextView>(R.id.tvMesaTitulo).text =
            dto.numeroMesa?.let { getString(R.string.mesa_format, it) }
                ?: getString(R.string.orden_format, dto.idPedido)
        item.findViewById<TextView>(R.id.tvPersonas).text = dto.operadorNombre.orEmpty()
        item.findViewById<TextView>(R.id.tvHora).text = formatearHoraApi(dto.creado)
        item.findViewById<TextView>(R.id.tvProductos).text = dto.productos.joinToString("\n")

        val tvEstado = item.findViewById<TextView>(R.id.tvEstado)
        val estadoEnum = estadoApiToEnum(dto.estado)
        bindEstadoOrden(tvEstado, estadoEnum)

        val btnAvanzar = item.findViewById<TextView>(R.id.btnAvanzar)
        val puedeAvanzar = estadoEnum == EstadoOrdenPhone.Pendiente || estadoEnum == EstadoOrdenPhone.EnPreparacion
        btnAvanzar.visibility = if (puedeAvanzar) View.VISIBLE else View.GONE

        btnAvanzar.setOnClickListener {
            val siguienteEstado = if (estadoEnum == EstadoOrdenPhone.Pendiente) {
                "En preparacion"
            } else {
                "Listo"
            }
            actualizarEstadoApi(dto.idPedido, siguienteEstado)
        }
        return item
    }

    private fun actualizarEstadoApi(pedidoId: Int, nuevoEstado: String) {
        lifecycleScope.launch {
            try {
                val response = ApiClient.apiService.actualizarEstadoSalon(
                    pedidoId,
                    OrdenSalonEstadoDto(estado = nuevoEstado)
                )
                if (response.isSuccessful) {
                    Toast.makeText(this@ShellActivity, "Estado actualizado", Toast.LENGTH_SHORT).show()
                    showGestionOrdenes()
                } else {
                    Toast.makeText(this@ShellActivity, "Transición no válida", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ShellActivity, "Error de conexión", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun normalizarEstadoApi(estado: String): String =
        estado.trim().lowercase().replace(" ", "")

    private fun estadoApiToEnum(estado: String): EstadoOrdenPhone = when (normalizarEstadoApi(estado)) {
        "pendiente" -> EstadoOrdenPhone.Pendiente
        "enpreparacion" -> EstadoOrdenPhone.EnPreparacion
        "listo" -> EstadoOrdenPhone.Listo
        "recogida" -> EstadoOrdenPhone.Recogida
        "entregado" -> EstadoOrdenPhone.Entregado
        "pagado" -> EstadoOrdenPhone.Pagado
        "cancelado" -> EstadoOrdenPhone.Cancelado
        else -> EstadoOrdenPhone.Pendiente
    }

    private fun formatearHoraApi(fechaIso: String): String {
        val horaPart = fechaIso.split("T").getOrNull(1)?.take(5)
        return horaPart ?: fechaIso
    }

    private fun bindEstadoOrden(tv: TextView, estado: EstadoOrdenPhone) {
        when (estado) {
            EstadoOrdenPhone.Pendiente -> {
                tv.text = getString(R.string.estado_pendiente)
                tv.setTextColor(ContextCompat.getColor(this, R.color.arcano_muted))
                tv.setBackgroundResource(R.drawable.bg_chip_desp)
            }
            EstadoOrdenPhone.EnPreparacion -> {
                tv.text = getString(R.string.estado_en_preparacion)
                tv.setTextColor(ContextCompat.getColor(this, R.color.arcano_amber))
                tv.setBackgroundResource(R.drawable.bg_chip_amber)
            }
            EstadoOrdenPhone.Listo -> {
                tv.text = getString(R.string.estado_listo)
                tv.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_op_fg))
                tv.setBackgroundResource(R.drawable.bg_chip_entregado)
            }
            EstadoOrdenPhone.Recogida -> {
                tv.text = getString(R.string.estado_recogida)
                tv.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_admin_fg))
                tv.setBackgroundResource(R.drawable.bg_chip_admin)
            }
            EstadoOrdenPhone.Entregado -> {
                tv.text = getString(R.string.estado_entregado)
                tv.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_op_fg))
                tv.setBackgroundResource(R.drawable.bg_chip_entregado)
            }
            EstadoOrdenPhone.Pagado -> {
                tv.text = getString(R.string.estado_pagado)
                tv.setTextColor(ContextCompat.getColor(this, R.color.arcano_chip_desp_fg))
                tv.setBackgroundResource(R.drawable.bg_chip_desp)
            }
            EstadoOrdenPhone.Cancelado -> {
                tv.text = getString(R.string.estado_cancelado)
                tv.setTextColor(ContextCompat.getColor(this, R.color.arcano_status_inactive))
                tv.setBackgroundResource(R.drawable.bg_chip_cancelado)
            }
        }
    }

    // ================================================================
    // CIERRE MESA (OPERADOR)
    // ================================================================
    private fun showCierreMesa() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_cierre_mesa, contentContainer, false)
        val chips = view.findViewById<LinearLayout>(R.id.listaMesasCobro)
        val tvSin = view.findViewById<TextView>(R.id.tvSinCuentas)
        val bloque = view.findViewById<LinearLayout>(R.id.bloqueResumen)
        val tvMesaGrande = view.findViewById<TextView>(R.id.tvMesaGrande)
        val listaLineas = view.findViewById<LinearLayout>(R.id.listaLineasCuenta)
        val tvSubtotal = view.findViewById<TextView>(R.id.tvSubtotal)
        val tvTotal = view.findViewById<TextView>(R.id.tvTotalCuenta)
        val btnEfectivo = view.findViewById<TextView>(R.id.btnEfectivo)
        val btnTarjeta = view.findViewById<TextView>(R.id.btnTarjeta)
        val btnConfirmar = view.findViewById<TextView>(R.id.btnConfirmarPago)

        fun pintarMetodo() {
            val efectivo = metodoPago == MetodoPago.Efectivo
            btnEfectivo.setBackgroundResource(if (efectivo) R.drawable.bg_chip_mesa_selected else R.drawable.bg_chip_mesa)
            btnTarjeta.setBackgroundResource(if (!efectivo) R.drawable.bg_chip_mesa_selected else R.drawable.bg_chip_mesa)
            btnEfectivo.setTextColor(ContextCompat.getColor(this, if (efectivo) R.color.arcano_text else R.color.arcano_muted))
            btnTarjeta.setTextColor(ContextCompat.getColor(this, if (!efectivo) R.color.arcano_text else R.color.arcano_muted))
        }

        fun pintarResumenApi(cuenta: CuentaMesaDto) {
            bloque.visibility = View.VISIBLE
            tvMesaGrande.text = cuenta.numeroMesa.toString()
            listaLineas.removeAllViews()
            for (linea in cuenta.lineas) {
                val row = layoutInflater.inflate(R.layout.item_linea_cuenta, listaLineas, false)
                row.findViewById<TextView>(R.id.tvLinea).text =
                    getString(R.string.linea_producto_format, linea.cantidad, linea.productoNombre)
                row.findViewById<TextView>(R.id.tvLineaPrecio).text =
                    getString(R.string.precio_format, linea.subtotal)
                listaLineas.addView(row)
            }
            tvSubtotal.text = getString(R.string.precio_format, cuenta.total)
            tvTotal.text = getString(R.string.precio_format, cuenta.total)
        }

        fun cargarCuenta(mesaId: Int) {
            lifecycleScope.launch {
                try {
                    val response = ApiClient.apiService.obtenerCuentaMesa(mesaId)
                    if (response.isSuccessful && response.body() != null) {
                        pintarResumenApi(response.body()!!)
                    } else {
                        bloque.visibility = View.GONE
                        Toast.makeText(this@ShellActivity, "Sin cuenta para esta mesa", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@ShellActivity, "Error al cargar cuenta", Toast.LENGTH_SHORT).show()
                }
            }
        }

        fun pintarChips() {
            chips.removeAllViews()
            val mesas = mesasCobroCache
            if (mesas.isEmpty()) {
                tvSin.visibility = View.VISIBLE
                bloque.visibility = View.GONE
                mesaCobroId = null
                return
            }
            tvSin.visibility = View.GONE
            if (mesaCobroId == null || mesas.none { it.mesaId == mesaCobroId }) {
                mesaCobroId = mesas.first().mesaId
            }
            for (mesa in mesas) {
                val chip = layoutInflater.inflate(R.layout.item_mesa_chip, chips, false) as TextView
                chip.text = getString(R.string.mesa_format, mesa.numeroMesa)
                val selected = mesa.mesaId == mesaCobroId
                chip.setBackgroundResource(if (selected) R.drawable.bg_chip_mesa_selected else R.drawable.bg_chip_mesa)
                chip.setTextColor(ContextCompat.getColor(this, if (selected) R.color.arcano_red else R.color.arcano_text))
                chip.setOnClickListener {
                    mesaCobroId = mesa.mesaId
                    pintarChips()
                    mesaCobroId?.let { cargarCuenta(it) }
                }
                chips.addView(chip)
            }
        }

        btnEfectivo.setOnClickListener { metodoPago = MetodoPago.Efectivo; pintarMetodo() }
        btnTarjeta.setOnClickListener { metodoPago = MetodoPago.Tarjeta; pintarMetodo() }
        btnConfirmar.setOnClickListener {
            val mesaId = mesaCobroId
            if (mesaId == null) {
                Toast.makeText(this, R.string.elige_mesa_cobro, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val metodo = if (metodoPago == MetodoPago.Efectivo) "Efectivo" else "Tarjeta"
            btnConfirmar.isEnabled = false
            lifecycleScope.launch {
                try {
                    val response = ApiClient.apiService.cerrarMesa(mesaId, CerrarMesaDto(metodo))
                    if (response.isSuccessful) {
                        Toast.makeText(this@ShellActivity, R.string.pago_ok, Toast.LENGTH_SHORT).show()
                        mesaCobroId = null
                        showCierreMesa()
                    } else {
                        Toast.makeText(this@ShellActivity, "No se pudo cerrar la mesa", Toast.LENGTH_SHORT).show()
                        btnConfirmar.isEnabled = true
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@ShellActivity, "Error de conexión", Toast.LENGTH_SHORT).show()
                    btnConfirmar.isEnabled = true
                }
            }
        }

        pintarMetodo()
        contentContainer.addView(view)

        lifecycleScope.launch {
            try {
                val response = ApiClient.apiService.mesasCobroPendiente()
                if (response.isSuccessful && response.body() != null) {
                    mesasCobroCache = response.body()!!
                    pintarChips()
                    mesaCobroId?.let { cargarCuenta(it) }
                } else {
                    tvSin.visibility = View.VISIBLE
                    bloque.visibility = View.GONE
                }
            } catch (e: Exception) {
                Toast.makeText(this@ShellActivity, "Error al cargar mesas con cuenta", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ================================================================
    // PANTALLAS INTEGRADAS A LA API (.NET) - HISTORIAL
    // ================================================================
    private fun showHistorial() {
        when (rol) {
            Rol.Administrador -> showHistorialAdmin()
            Rol.Despachador -> showHistorialApi()
            Rol.Operador -> showHistorialOperadorApi()
            else -> showHistorialMock()
        }
    }

    private fun showHistorialAdmin() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_historial, contentContainer, false)
        bindHeader(view, getString(R.string.titulo_historial))
        val lista = view.findViewById<LinearLayout>(R.id.listaHistorial)
        val vacio = view.findViewById<TextView>(R.id.tvVacio)
        val etBuscar = view.findViewById<EditText>(R.id.etBuscar)
        var historialActual: List<OrdenPhone> = emptyList()

        fun render(query: String) {
            lista.removeAllViews()
            val q = query.trim().lowercase()
            val items = if (q.isEmpty()) {
                historialActual
            } else {
                historialActual.filter {
                    it.mesa.toString().contains(q) || it.numeroOrden.toString().contains(q)
                }
            }
            vacio.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            for (orden in items) {
                lista.addView(buildOrdenItem(orden, lista))
            }
        }

        etBuscar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                render(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        contentContainer.addView(view)
        val token = SessionRepository.accessToken
        if (token.isNullOrBlank()) {
            Toast.makeText(this, "No se encontró la sesión.", Toast.LENGTH_SHORT).show()
            return
        }

        HistorialApiClient.obtenerHistorialAsync(token) { result ->
            runOnUiThread {
                when (result) {
                    is HistorialResult.Ok -> {
                        historialActual = result.ordenes
                        render(etBuscar.text?.toString().orEmpty())
                    }
                    is HistorialResult.Error -> {
                        historialActual = emptyList()
                        render("")
                        Toast.makeText(this, result.mensaje, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun buildOrdenItem(orden: OrdenPhone, parent: LinearLayout): View {
        val item = layoutInflater.inflate(R.layout.item_orden, parent, false)
        item.findViewById<TextView>(R.id.tvMesa).text = getString(R.string.mesa_format, orden.mesa)
        item.findViewById<TextView>(R.id.tvOrden).text = getString(R.string.orden_format, orden.numeroOrden)
        item.findViewById<TextView>(R.id.tvFecha).text = orden.fecha
        item.findViewById<TextView>(R.id.tvTotal).text = getString(R.string.precio_format, orden.total)
        bindEstadoOrden(item.findViewById(R.id.tvEstado), orden.estado)
        return item
    }

    private fun showHistorialOperadorApi() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_historial, contentContainer, false)
        bindHeader(view, getString(R.string.titulo_historial))

        val lista = view.findViewById<LinearLayout>(R.id.listaHistorial)
        val vacio = view.findViewById<TextView>(R.id.tvVacio)
        view.findViewById<EditText>(R.id.etBuscar).visibility = View.GONE

        lifecycleScope.launch {
            try {
                val response = ApiClient.apiService.historialOperadorDia()
                if (response.isSuccessful && response.body() != null) {
                    val historial = response.body()!!
                    vacio.visibility = if (historial.isEmpty()) View.VISIBLE else View.GONE
                    lista.removeAllViews()
                    for (ordenDto in historial) {
                        lista.addView(buildHistorialItemApi(ordenDto, lista))
                    }
                } else {
                    Toast.makeText(this@ShellActivity, "Fallo al cargar historial", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@ShellActivity, "Error de red al traer historial", Toast.LENGTH_SHORT).show()
            }
        }
        contentContainer.addView(view)
    }

    private fun showHistorialMock() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_historial, contentContainer, false)
        bindHeader(view, getString(R.string.titulo_historial))

        val lista = view.findViewById<LinearLayout>(R.id.listaHistorial)
        val vacio = view.findViewById<TextView>(R.id.tvVacio)
        val etBuscar = view.findViewById<EditText>(R.id.etBuscar)

        fun render(query: String) {
            lista.removeAllViews()
            val items = MockOrdenesRepository.buscarHistorial(query)
            vacio.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
            for (orden in items) {
                val item = layoutInflater.inflate(R.layout.item_orden, lista, false)
                item.findViewById<TextView>(R.id.tvMesa).text = getString(R.string.mesa_format, orden.mesa)
                item.findViewById<TextView>(R.id.tvOrden).text = getString(R.string.orden_format, orden.numeroOrden)
                item.findViewById<TextView>(R.id.tvFecha).text = orden.fecha
                item.findViewById<TextView>(R.id.tvTotal).text = getString(R.string.precio_format, orden.total)
                val tvEstado = item.findViewById<TextView>(R.id.tvEstado)
                bindEstadoOrden(tvEstado, orden.estado)
                lista.addView(item)
            }
        }

        etBuscar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })

        render("")
        contentContainer.addView(view)
    }

    private fun showHistorialApi() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_historial, contentContainer, false)
        bindHeader(view, getString(R.string.titulo_historial))

        val lista = view.findViewById<LinearLayout>(R.id.listaHistorial)
        val vacio = view.findViewById<TextView>(R.id.tvVacio)

        lifecycleScope.launch {
            try {
                val response = ApiClient.apiService.obtenerHistorialDia()
                if (response.isSuccessful && response.body() != null) {
                    val historial = response.body()!!
                    vacio.visibility = if (historial.isEmpty()) View.VISIBLE else View.GONE
                    lista.removeAllViews()
                    for (ordenDto in historial) {
                        lista.addView(buildHistorialItemApi(ordenDto, lista))
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(this@ShellActivity, "Error de red al traer historial", Toast.LENGTH_SHORT).show()
            }
        }
        contentContainer.addView(view)
    }

    private fun buildHistorialItemApi(dto: HistorialPedidoResponseDto, parent: LinearLayout): View {
        val item = layoutInflater.inflate(R.layout.item_orden, parent, false)
        val mesaTxt = dto.numeroMesa?.let { getString(R.string.mesa_format, it) }
            ?: "Mesero: ${dto.nombreMesero}"
        item.findViewById<TextView>(R.id.tvMesa).text = mesaTxt
        item.findViewById<TextView>(R.id.tvOrden).text = "Orden #${dto.pedidoId}"
        item.findViewById<TextView>(R.id.tvFecha).text = dto.fecha.split("T").firstOrNull() ?: dto.fecha

        val productosStr = dto.productos.joinToString("\n")
        val tvProductos = item.findViewById<TextView>(R.id.tvProductos)
        if (productosStr.isNotBlank()) {
            tvProductos.visibility = View.VISIBLE
            tvProductos.text = productosStr
        } else {
            tvProductos.visibility = View.GONE
        }
        item.findViewById<TextView>(R.id.tvTotal).text =
            getString(R.string.precio_format, dto.total)

        val tvEstado = item.findViewById<TextView>(R.id.tvEstado)
        bindEstadoOrden(tvEstado, estadoApiToEnum(dto.estado))

        return item
    }

    // ================================================================
    // CUENTA Y OTROS
    // ================================================================
    private fun showCuenta() {
        contentContainer.removeAllViews()
        val view = layoutInflater.inflate(R.layout.content_cuenta, contentContainer, false)
        view.findViewById<TextView>(R.id.tvCuentaNombre).text = nombre
        view.findViewById<TextView>(R.id.tvCuentaCorreo).text = getString(R.string.cuenta_correo_format, correo)
        view.findViewById<TextView>(R.id.tvCuentaRol).text = getString(R.string.cuenta_rol_format, rolLabel())

        view.findViewById<TextView>(R.id.btnAdminUsuarios).visibility = View.GONE
        view.findViewById<TextView>(R.id.btnCerrarSesion).setOnClickListener {
            SessionRepository.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
        contentContainer.addView(view)
    }

    private fun rolLabel(): String = when (rol) {
        Rol.Administrador -> getString(R.string.rol_admin)
        Rol.Despachador -> getString(R.string.rol_despachador)
        Rol.Operador -> getString(R.string.rol_operador)
    }
}