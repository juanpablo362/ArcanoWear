package com.example.arcanowear

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.arcanowear.data.OrdenSalonListaDto
import com.example.arcanowear.wear.PhoneBridge
import com.example.arcanowear.wear.WatchSessionWatcher
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var listaPendientes: LinearLayout
    private lateinit var tvSinPendientes: TextView
    private lateinit var watcher: WatchSessionWatcher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        listaPendientes = findViewById(R.id.listaPendientes)
        tvSinPendientes = findViewById(R.id.tvSinPendientes)
        watcher = WatchSessionWatcher(this, requiereOperador = true)
    }

    override fun onStart() {
        super.onStart()
        watcher.start()
    }

    override fun onStop() {
        watcher.stop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        cargarPendientes()
    }

    private fun cargarPendientes() {
        listaPendientes.removeAllViews()
        lifecycleScope.launch {
            val result = PhoneBridge.pendientes(this@MainActivity)
            result.fold(
                onSuccess = { renderPendientes(it) },
                onFailure = {
                    Toast.makeText(
                        this@MainActivity,
                        it.message ?: getString(R.string.error_cargar_pendientes),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }
    }

    private fun renderPendientes(pendientes: List<OrdenSalonListaDto>) {
        listaPendientes.removeAllViews()
        if (pendientes.isEmpty()) {
            tvSinPendientes.visibility = View.VISIBLE
            return
        }

        tvSinPendientes.visibility = View.GONE
        val inflater = LayoutInflater.from(this)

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

            listaPendientes.addView(item)
        }
    }
}
