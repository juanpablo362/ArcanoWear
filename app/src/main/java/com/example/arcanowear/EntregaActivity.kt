package com.example.arcanowear

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.arcanowear.wear.PhoneBridge
import com.example.arcanowear.wear.WatchSessionWatcher
import kotlinx.coroutines.launch

class EntregaActivity : AppCompatActivity() {

    private var pedidoId: Int = 0
    private lateinit var watcher: WatchSessionWatcher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_entrega)
        watcher = WatchSessionWatcher(this, requiereOperador = true)

        pedidoId = intent.getIntExtra(OrdenExtras.PEDIDO_ID, 0)
        if (pedidoId <= 0) {
            finish()
            return
        }

        val tvMesa = findViewById<TextView>(R.id.tvMesa)
        val btnConfirmar = findViewById<LinearLayout>(R.id.btnConfirmarEntrega)
        val btnCancelar = findViewById<TextView>(R.id.btnCancelar)

        lifecycleScope.launch {
            PhoneBridge.obtenerOrden(this@EntregaActivity, pedidoId).onSuccess { orden ->
                tvMesa.text = getString(R.string.mesa_format, orden.numeroMesa ?: 0)
            }
        }

        btnConfirmar.setOnClickListener {
            btnConfirmar.isEnabled = false
            lifecycleScope.launch {
                val result = PhoneBridge.entregar(this@EntregaActivity, pedidoId)
                result.fold(
                    onSuccess = { finish() },
                    onFailure = {
                        Toast.makeText(
                            this@EntregaActivity,
                            it.message ?: getString(R.string.error_entregar),
                            Toast.LENGTH_SHORT
                        ).show()
                        btnConfirmar.isEnabled = true
                    }
                )
            }
        }

        btnCancelar.setOnClickListener {
            finish()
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
