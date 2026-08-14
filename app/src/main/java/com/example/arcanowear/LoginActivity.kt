package com.example.arcanowear

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.arcanowear.data.AuthApiClient
import com.example.arcanowear.data.LoginResult
import com.example.arcanowear.data.SessionRepository

class LoginActivity : AppCompatActivity() {

    private lateinit var etCorreo: EditText
    private lateinit var etPassword: EditText
    private lateinit var tvError: TextView
    private lateinit var btnLogin: TextView
    private var cargando = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (SessionRepository.accessToken != null) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_login)

        etCorreo = findViewById(R.id.etCorreo)
        etPassword = findViewById(R.id.etPassword)
        tvError = findViewById(R.id.tvError)
        btnLogin = findViewById(R.id.btnLogin)

        btnLogin.setOnClickListener { intentarLogin() }
    }

    private fun intentarLogin() {
        if (cargando) return
        val correo = etCorreo.text.toString()
        val password = etPassword.text.toString()
        if (correo.isBlank() || password.isBlank()) {
            mostrarError(getString(R.string.login_campos_obligatorios))
            return
        }
        cargando = true
        btnLogin.isEnabled = false
        AuthApiClient.loginAsync(correo, password) { result ->
            runOnUiThread {
                cargando = false
                btnLogin.isEnabled = true
                when (result) {
                    is LoginResult.Ok -> {
                        SessionRepository.guardar(result.sesion)
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    }
                    is LoginResult.Error -> mostrarError(result.mensaje)
                }
            }
        }
    }

    private fun mostrarError(msg: String) {
        tvError.text = msg
        tvError.visibility = View.VISIBLE
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
