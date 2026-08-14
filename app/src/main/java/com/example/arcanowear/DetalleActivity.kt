package com.example.arcanowear

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.arcanowear.wear.PhoneBridge
import com.example.arcanowear.wear.WatchSessionWatcher
import kotlinx.coroutines.launch

class DetalleActivity : AppCompatActivity() {

    private var pedidoId: Int = 0
    private lateinit var watcher: WatchSessionWatcher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalle)
        watcher = WatchSessionWatcher(this, requiereOperador = true)

        pedidoId = intent.getIntExtra(OrdenExtras.PEDIDO_ID, 0)
        if (pedidoId <= 0) {
            finish()
            return
        }

        val tvMesa = findViewById<TextView>(R.id.tvMesa)
        val tvEstado = findViewById<TextView>(R.id.tvEstado)
        val listaProductos = findViewById<LinearLayout>(R.id.listaProductos)
        val btnConfirmar = findViewById<TextView>(R.id.btnConfirmarRecoleccion)

        tvEstado.text = getString(R.string.estado_listo)

        lifecycleScope.launch {
            val result = PhoneBridge.obtenerOrden(this@DetalleActivity, pedidoId)
            result.fold(
                onSuccess = { orden ->
                    tvMesa.text = getString(R.string.mesa_format, orden.numeroMesa ?: 0)
                    val inflater = LayoutInflater.from(this@DetalleActivity)
                    for (linea in orden.lineas) {
                        val fila = inflater.inflate(R.layout.item_producto, listaProductos, false)
                        fila.findViewById<TextView>(R.id.tvProducto).text =
                            getString(R.string.producto_format, linea.cantidad, linea.productoNombre)
                        listaProductos.addView(fila)
                    }
                },
                onFailure = {
                    Toast.makeText(
                        this@DetalleActivity,
                        it.message ?: "Orden no encontrada",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                }
            )
        }

        btnConfirmar.setOnClickListener {
            btnConfirmar.isEnabled = false
            lifecycleScope.launch {
                val result = PhoneBridge.recoger(this@DetalleActivity, pedidoId)
                result.fold(
                    onSuccess = {
                        val intent = Intent(this@DetalleActivity, EntregaActivity::class.java)
                        intent.putExtra(OrdenExtras.PEDIDO_ID, pedidoId)
                        startActivity(intent)
                        finish()
                    },
                    onFailure = {
                        Toast.makeText(
                            this@DetalleActivity,
                            it.message ?: getString(R.string.error_recoger),
                            Toast.LENGTH_SHORT
                        ).show()
                        btnConfirmar.isEnabled = true
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        watcher.start()
    }

    override fun onStop() {
        watcher.stop()
        super.onStop()
    }
}
