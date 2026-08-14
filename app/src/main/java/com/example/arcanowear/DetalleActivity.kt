package com.example.arcanowear

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.arcanowear.data.ApiClient
import com.example.arcanowear.data.SessionRepository
import kotlinx.coroutines.launch

class DetalleActivity : AppCompatActivity() {

    private var pedidoId: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (SessionRepository.accessToken == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_detalle)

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
            try {
                val response = ApiClient.apiService.obtenerOrden(pedidoId)
                if (response.isSuccessful && response.body() != null) {
                    val orden = response.body()!!
                    tvMesa.text = getString(R.string.mesa_format, orden.numeroMesa ?: 0)
                    val inflater = LayoutInflater.from(this@DetalleActivity)
                    for (linea in orden.lineas) {
                        val fila = inflater.inflate(R.layout.item_producto, listaProductos, false)
                        fila.findViewById<TextView>(R.id.tvProducto).text =
                            getString(R.string.producto_format, linea.cantidad, linea.productoNombre)
                        listaProductos.addView(fila)
                    }
                } else {
                    Toast.makeText(this@DetalleActivity, "Orden no encontrada", Toast.LENGTH_SHORT).show()
                    finish()
                }
            } catch (e: Exception) {
                Toast.makeText(this@DetalleActivity, "Error de conexión", Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        btnConfirmar.setOnClickListener {
            btnConfirmar.isEnabled = false
            lifecycleScope.launch {
                try {
                    val response = ApiClient.apiService.watchRecoger(pedidoId)
                    if (response.isSuccessful) {
                        val intent = Intent(this@DetalleActivity, EntregaActivity::class.java)
                        intent.putExtra(OrdenExtras.PEDIDO_ID, pedidoId)
                        startActivity(intent)
                        finish()
                    } else {
                        Toast.makeText(this@DetalleActivity, R.string.error_recoger, Toast.LENGTH_SHORT).show()
                        btnConfirmar.isEnabled = true
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@DetalleActivity, R.string.error_recoger, Toast.LENGTH_SHORT).show()
                    btnConfirmar.isEnabled = true
                }
            }
        }
    }
}
