package com.example.arcanowear

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.arcanowear.data.OrdenSalonListaDto
import com.example.arcanowear.wear.PhoneBridge
import com.example.arcanowear.wear.WatchAlertHelper
import com.example.arcanowear.wear.WatchSessionWatcher
import com.example.arcanowear.wear.WearBridgePaths
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MainActivity : AppCompatActivity(), DataClient.OnDataChangedListener {

    private lateinit var scrollPendientes: ScrollView
    private lateinit var listaPendientes: LinearLayout
    private lateinit var tvSinPendientes: TextView
    private lateinit var overlayAlertaContainer: FrameLayout
    private lateinit var watcher: WatchSessionWatcher

    private val dataClient by lazy { Wearable.getDataClient(this) }
    private val refreshMutex = Mutex()
    private var refreshJob: Job? = null
    private var overlayJob: Job? = null
    private var highlightJob: Job? = null

    private var idsListoAnteriores: Set<Int> = emptySet()
    private var cargaInicial = true
    private var pedidoResaltar: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        scrollPendientes = findViewById(R.id.scrollPendientes)
        listaPendientes = findViewById(R.id.listaPendientes)
        tvSinPendientes = findViewById(R.id.tvSinPendientes)
        overlayAlertaContainer = findViewById(R.id.overlayAlertaContainer)
        watcher = WatchSessionWatcher(this, requiereOperador = true)

        pedidoResaltar = intent.getIntExtra(OrdenExtras.PEDIDO_ID, -1).takeIf { it > 0 }
        solicitarPermisoNotificacionesSiFalta()
    }

    private fun solicitarPermisoNotificacionesSiFalta() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIF)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pedidoResaltar = intent.getIntExtra(OrdenExtras.PEDIDO_ID, -1).takeIf { it > 0 }
        lifecycleScope.launch { refrescarPendientes(mostrarError = false) }
    }

    override fun onStart() {
        super.onStart()
        watcher.start()
        dataClient.addListener(this)
        iniciarAutoRefresh()
    }

    override fun onStop() {
        refreshJob?.cancel()
        refreshJob = null
        overlayJob?.cancel()
        highlightJob?.cancel()
        dataClient.removeListener(this)
        watcher.stop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { refrescarPendientes(mostrarError = true) }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        dataEvents.use { buffer ->
            for (event in buffer) {
                if (event.type != DataEvent.TYPE_CHANGED) continue
                if (event.dataItem.uri.path != WearBridgePaths.PENDIENTES) continue
                lifecycleScope.launch { refrescarPendientes(mostrarError = false) }
            }
        }
    }

    private fun iniciarAutoRefresh() {
        refreshJob?.cancel()
        refreshJob = lifecycleScope.launch {
            refrescarPendientes(mostrarError = true)
            while (isActive) {
                delay(REFRESH_INTERVAL_MS)
                refrescarPendientes(mostrarError = false)
            }
        }
    }

    private suspend fun refrescarPendientes(mostrarError: Boolean) {
        refreshMutex.withLock {
            val result = PhoneBridge.pendientes(this@MainActivity)
            result.fold(
                onSuccess = { renderPendientes(it) },
                onFailure = {
                    if (mostrarError) {
                        Toast.makeText(
                            this@MainActivity,
                            it.message ?: getString(R.string.error_cargar_pendientes),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            )
        }
    }

    private fun renderPendientes(pendientes: List<OrdenSalonListaDto>) {
        val idsListoActuales = pendientes
            .filter { it.estado.equals("Listo", ignoreCase = true) }
            .map { it.idPedido }
            .toSet()

        val nuevasListo = if (cargaInicial) {
            emptyList()
        } else {
            pendientes.filter {
                it.estado.equals("Listo", ignoreCase = true) &&
                    it.idPedido !in idsListoAnteriores
            }
        }

        listaPendientes.removeAllViews()
        if (pendientes.isEmpty()) {
            tvSinPendientes.visibility = View.VISIBLE
            idsListoAnteriores = emptySet()
            cargaInicial = false
            return
        }

        tvSinPendientes.visibility = View.GONE
        val inflater = LayoutInflater.from(this)
        val vistasPorPedido = mutableMapOf<Int, View>()

        for (orden in pendientes) {
            val item = inflater.inflate(R.layout.item_orden_pendiente, listaPendientes, false)
            val iconBg = item.findViewById<View>(R.id.iconBg)
            val tvMesa = item.findViewById<TextView>(R.id.tvMesa)
            val tvEstado = item.findViewById<TextView>(R.id.tvEstado)
            val tvChevron = item.findViewById<TextView>(R.id.tvChevron)

            val mesaNum = orden.numeroMesa ?: orden.idPedido
            tvMesa.text = getString(R.string.mesa_format, mesaNum)

            val esRecogida = orden.estado.equals("Recogida", ignoreCase = true)
            if (esRecogida) {
                item.setBackgroundResource(R.drawable.bg_pill_accent)
                iconBg.setBackgroundResource(R.drawable.bg_circle_icon_red)
                tvEstado.text = getString(R.string.estado_recogida)
                tvEstado.setTextColor(ContextCompat.getColor(this, R.color.arcano_red))
                tvChevron.setTextColor(ContextCompat.getColor(this, R.color.arcano_red))
            } else {
                item.setBackgroundResource(R.drawable.bg_pill)
                iconBg.setBackgroundResource(R.drawable.bg_circle_icon)
                tvEstado.text = getString(R.string.estado_listo)
                tvEstado.setTextColor(ContextCompat.getColor(this, R.color.arcano_gray))
                tvChevron.setTextColor(ContextCompat.getColor(this, R.color.white))
            }

            item.setOnClickListener {
                val destino = if (esRecogida) {
                    Intent(this, EntregaActivity::class.java)
                } else {
                    Intent(this, DetalleActivity::class.java)
                }
                destino.putExtra(OrdenExtras.PEDIDO_ID, orden.idPedido)
                startActivity(destino)
            }

            item.tag = orden.idPedido
            vistasPorPedido[orden.idPedido] = item
            listaPendientes.addView(item)
        }

        idsListoAnteriores = idsListoActuales
        cargaInicial = false

        val resaltarDesdeNotif = pedidoResaltar
        if (resaltarDesdeNotif != null && vistasPorPedido.containsKey(resaltarDesdeNotif)) {
            scrollAlPedido(resaltarDesdeNotif, vistasPorPedido[resaltarDesdeNotif])
            resaltarItem(vistasPorPedido[resaltarDesdeNotif])
            pedidoResaltar = null
        }

        if (nuevasListo.isNotEmpty()) {
            val ultimaNueva = nuevasListo.last()
            dispararAlerta(ultimaNueva, vistasPorPedido[ultimaNueva.idPedido])
        }
    }

    private fun dispararAlerta(orden: OrdenSalonListaDto, itemView: View?) {
        val mesaNum = orden.numeroMesa ?: orden.idPedido
        val enPrimerPlano = lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED) &&
            WatchAlertHelper.pantallaInteractiva(this)

        if (enPrimerPlano) {
            WatchAlertHelper.vibrarNuevaOrden(this)
            mostrarOverlay(mesaNum) {
                scrollAlPedido(orden.idPedido, itemView)
                resaltarItem(itemView)
            }
        } else {
            WatchAlertHelper.mostrarNotificacionOrdenLista(this, orden.idPedido, mesaNum)
        }
    }

    private fun mostrarOverlay(numeroMesa: Int, alOcultar: () -> Unit) {
        overlayJob?.cancel()
        overlayAlertaContainer.removeAllViews()
        val overlay = layoutInflater.inflate(R.layout.activity_alerta_orden, overlayAlertaContainer, false)
        overlay.findViewById<TextView>(R.id.tvAlertaMesa).text =
            getString(R.string.alerta_orden_lista, numeroMesa)
        overlayAlertaContainer.addView(overlay)
        overlayAlertaContainer.visibility = View.VISIBLE

        overlayJob = lifecycleScope.launch {
            delay(OVERLAY_DURATION_MS)
            overlayAlertaContainer.visibility = View.GONE
            overlayAlertaContainer.removeAllViews()
            alOcultar()
        }
    }

    private fun scrollAlPedido(pedidoId: Int, itemView: View?) {
        val target = itemView ?: listaPendientes.findViewWithTag<View>(pedidoId)
        target?.post {
            scrollPendientes.smoothScrollTo(0, target.bottom + scrollPendientes.scrollY)
            scrollPendientes.post {
                scrollPendientes.fullScroll(View.FOCUS_DOWN)
            }
        } ?: scrollPendientes.post {
            scrollPendientes.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun resaltarItem(itemView: View?) {
        val item = itemView ?: return
        highlightJob?.cancel()
        item.setBackgroundResource(R.drawable.bg_pill_accent)
        highlightJob = lifecycleScope.launch {
            val animator = ObjectAnimator.ofFloat(item, View.ALPHA, 1f, 0.55f, 1f).apply {
                duration = HIGHLIGHT_PULSE_MS
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            }
            animator.start()
            delay(HIGHLIGHT_DURATION_MS)
            animator.cancel()
            item.alpha = 1f
            val tvEstado = item.findViewById<TextView>(R.id.tvEstado)
            if (tvEstado.text.toString() != getString(R.string.estado_recogida)) {
                item.setBackgroundResource(R.drawable.bg_pill)
            }
        }
    }

    companion object {
        private const val REQUEST_NOTIF = 9001
        private const val REFRESH_INTERVAL_MS = 12_000L
        private const val OVERLAY_DURATION_MS = 2_500L
        private const val HIGHLIGHT_DURATION_MS = 3_000L
        private const val HIGHLIGHT_PULSE_MS = 600L
    }
}
