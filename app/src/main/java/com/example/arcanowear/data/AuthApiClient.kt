package com.example.arcanowear.data

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

object AuthApiClient {

    private val executor = Executors.newSingleThreadExecutor()

    fun loginAsync(correo: String, password: String, onResult: (LoginResult) -> Unit) {
        executor.execute {
            onResult(login(correo, password))
        }
    }

    fun login(correo: String, password: String): LoginResult {
        val correoLimpio = correo.trim()
        if (correoLimpio.isEmpty() || password.isEmpty()) {
            return LoginResult.Error("Correo y contraseña obligatorios.")
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(ApiConfig.LOGIN_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 45000
                readTimeout = 60000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }

            val body = JSONObject()
                .put("correo", correoLimpio)
                .put("password", password)
                .toString()

            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(body)
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.let { readBody(it) }.orEmpty()

            when (code) {
                200 -> parseSuccess(raw)
                401 -> LoginResult.Error("Credenciales incorrectas.")
                else -> LoginResult.Error("Error del servidor ($code).")
            }
        } catch (_: Exception) {
            LoginResult.Error("Sin conexión con la API.")
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseSuccess(raw: String): LoginResult {
        return try {
            val json = JSONObject(raw)
            val usuarioJson = json.getJSONObject("usuario")
            val rolApi = usuarioJson.getString("rol").trim().lowercase()
            if (rolApi != "operador") {
                return LoginResult.Error("Solo el rol Operador puede usar el reloj.")
            }
            LoginResult.Ok(
                SesionAuth(
                    accessToken = json.getString("accessToken"),
                    refreshToken = json.getString("refreshToken"),
                    expiresIn = json.optInt("expiresIn", 1800),
                    operadorId = usuarioJson.getInt("idUsuario"),
                    nombre = usuarioJson.getString("nombreUsuario")
                )
            )
        } catch (_: Exception) {
            LoginResult.Error("Respuesta inválida del servidor.")
        }
    }

    private fun readBody(stream: java.io.InputStream): String {
        return BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
            buildString {
                var line = reader.readLine()
                while (line != null) {
                    append(line)
                    line = reader.readLine()
                }
            }
        }
    }
}
