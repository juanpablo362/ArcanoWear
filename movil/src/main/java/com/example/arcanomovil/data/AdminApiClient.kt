package com.example.arcanomovil.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

object AdminApiClient {

    private val executor = Executors.newSingleThreadExecutor()

    // =========================
    // LISTAR USUARIOS
    // =========================

    fun listarUsuariosAsync(
        token: String,
        onResult: (UsuariosResult) -> Unit
    ) {
        executor.execute {
            onResult(listarUsuarios(token))
        }
    }

    private fun listarUsuarios(
        token: String
    ): UsuariosResult {

        var connection: HttpURLConnection? = null

        return try {

            connection = (
                    URL(ApiConfig.ADMIN_USUARIOS_URL)
                        .openConnection() as HttpURLConnection
                    ).apply {

                    requestMethod = "GET"

                    connectTimeout = 15000
                    readTimeout = 20000

                    setRequestProperty(
                        "Accept",
                        "application/json"
                    )

                    setRequestProperty(
                        "Authorization",
                        "Bearer $token"
                    )
                }

            val code = connection.responseCode

            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val raw = stream
                ?.let { readBody(it) }
                .orEmpty()

            when (code) {

                200 -> parseListaUsuarios(raw)

                401 -> UsuariosResult.Error(
                    "La sesión expiró. Inicia sesión nuevamente."
                )

                403 -> UsuariosResult.Error(
                    "No tienes permisos para consultar usuarios."
                )

                else -> UsuariosResult.Error(
                    "Error del servidor ($code)."
                )
            }

        } catch (e: Exception) {

            UsuariosResult.Error(
                "No se pudo conectar con la API."
            )

        } finally {

            connection?.disconnect()
        }
    }

    // =========================
    // CREAR USUARIO
    // =========================

    fun crearUsuarioAsync(
        token: String,
        nombre: String,
        correo: String,
        password: String,
        rol: Rol,
        onResult: (CrearUsuarioResult) -> Unit
    ) {
        executor.execute {

            val result = crearUsuario(
                token = token,
                nombre = nombre,
                correo = correo,
                password = password,
                rol = rol
            )

            onResult(result)
        }
    }

    private fun crearUsuario(
        token: String,
        nombre: String,
        correo: String,
        password: String,
        rol: Rol
    ): CrearUsuarioResult {

        var connection: HttpURLConnection? = null

        return try {

            connection = (
                    URL(ApiConfig.ADMIN_USUARIOS_URL)
                        .openConnection() as HttpURLConnection
                    ).apply {

                    requestMethod = "POST"

                    connectTimeout = 15000
                    readTimeout = 20000

                    doOutput = true

                    setRequestProperty(
                        "Content-Type",
                        "application/json; charset=utf-8"
                    )

                    setRequestProperty(
                        "Accept",
                        "application/json"
                    )

                    setRequestProperty(
                        "Authorization",
                        "Bearer $token"
                    )
                }

            val body = JSONObject()
                .put("nombre", nombre.trim())
                .put("email", correo.trim())
                .put("tipo", rol.name)
                .put("password", password)
                .toString()

            OutputStreamWriter(
                connection.outputStream,
                StandardCharsets.UTF_8
            ).use { writer ->

                writer.write(body)
                writer.flush()
            }

            val code = connection.responseCode

            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val raw = stream
                ?.let { readBody(it) }
                .orEmpty()

            when (code) {

                200 -> {
                    val usuario = parseUsuario(raw)

                    if (usuario != null) {
                        CrearUsuarioResult.Ok(usuario)
                    } else {
                        CrearUsuarioResult.Error(
                            "El usuario se creó, pero la respuesta no tiene el formato esperado."
                        )
                    }
                }

                400 -> CrearUsuarioResult.Error(
                    parseMensajeError(raw)
                        ?: "Los datos del usuario no son válidos."
                )

                401 -> CrearUsuarioResult.Error(
                    "La sesión expiró. Inicia sesión nuevamente."
                )

                403 -> CrearUsuarioResult.Error(
                    "No tienes permisos para crear usuarios."
                )

                500 -> CrearUsuarioResult.Error(
                    parseMensajeError(raw)
                        ?: "No se pudo guardar el usuario."
                )

                else -> CrearUsuarioResult.Error(
                    "Error del servidor ($code)."
                )
            }

        } catch (e: Exception) {

            CrearUsuarioResult.Error(
                "No se pudo conectar con la API."
            )

        } finally {

            connection?.disconnect()
        }
    }

    // =========================
    // PARSEO
    // =========================

    private fun parseListaUsuarios(
        raw: String
    ): UsuariosResult {

        return try {

            val array = JSONArray(raw)

            val usuarios = mutableListOf<Usuario>()

            for (i in 0 until array.length()) {

                val usuario =
                    parseUsuario(array.getJSONObject(i))

                if (usuario != null) {
                    usuarios.add(usuario)
                }
            }

            UsuariosResult.Ok(usuarios)

        } catch (e: Exception) {

            UsuariosResult.Error(
                "La respuesta de usuarios no tiene el formato esperado."
            )
        }
    }

    private fun parseUsuario(
        raw: String
    ): Usuario? {

        return try {

            parseUsuario(JSONObject(raw))

        } catch (e: Exception) {
            null
        }
    }

    private fun parseUsuario(
        json: JSONObject
    ): Usuario? {

        val rol = mapRol(
            json.optString("tipo")
        ) ?: return null

        return Usuario(
            id = json.getInt("id").toString(),
            nombre = json.optString("nombre"),
            correo = json.optString("email"),
            password = "",
            rol = rol,
            activo = json.optBoolean(
                "activo",
                true
            )
        )
    }

    private fun mapRol(
        rolApi: String
    ): Rol? {

        return when (
            rolApi.trim().lowercase()
        ) {

            "administrador" ->
                Rol.Administrador

            "despachador" ->
                Rol.Despachador

            "operador" ->
                Rol.Operador

            else -> null
        }
    }

    private fun parseMensajeError(
        raw: String
    ): String? {

        if (raw.isBlank()) {
            return null
        }

        return try {

            val json = JSONObject(raw)

            when {

                json.has("mensaje") ->
                    json.optString("mensaje")
                        .ifBlank { null }

                json.has("title") ->
                    json.optString("title")
                        .ifBlank { null }

                else -> null
            }

        } catch (e: Exception) {
            null
        }
    }

    private fun readBody(
        stream: java.io.InputStream
    ): String {

        return BufferedReader(
            InputStreamReader(
                stream,
                StandardCharsets.UTF_8
            )
        ).use { reader ->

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