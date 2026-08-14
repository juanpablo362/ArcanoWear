package com.example.arcanowear

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.arcanowear.data.ApiClient
import com.example.arcanowear.data.SessionRepository
import kotlinx.coroutines.launch

class EntregaActivity : AppCompatActivity() {

    private var pedidoId: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (SessionRepository.accessToken == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_entrega)

        pedidoId = intent.getIntExtra(OrdenExtras.PEDIDO_ID, 0)
        if (pedidoId <= 0) {
            finish()
            return
        }

        val tvMesa = findViewById<TextView>(R.id.tvMesa)
        val btnConfirmar = findViewById<LinearLayout>(R.id.btnConfirmarEntrega)
        val btnCancelar = findViewById<TextView>(R.id.btnCancelar)

        lifecycleScope.launch {
            try {
                val response = ApiClient.apiService.obtenerOrden(pedidoId)
                if (response.isSuccessful && response.body() != null) {
                    tvMesa.text = getString(R.string.mesa_format, response.body()!!.numeroMesa ?: 0)
                }
            } catch (_: Exception) {
                // mesa opcional en pantalla de entrega
            }
        }

        btnConfirmar.setOnClickListener {
            btnConfirmar.isEnabled = false
            lifecycleScope.launch {
                try {
                    val response = ApiClient.apiService.watchEntregar(pedidoId)
                    if (response.isSuccessful) {
                        finish()
                    } else {
                        Toast.makeText(this@EntregaActivity, R.string.error_entregar, Toast.LENGTH_SHORT).show()
                        btnConfirmar.isEnabled = true
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@EntregaActivity, R.string.error_entregar, Toast.LENGTH_SHORT).show()
                    btnConfirmar.isEnabled = true
                }
            }
        }

        btnCancelar.setOnClickListener {
            finish()
        }
    }
}
