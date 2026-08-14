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
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

object AdminApiClient {

    private val executor = Executors.newSingleThreadExecutor()
    private val httpClient = OkHttpClient()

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
// ACTUALIZAR USUARIO
// =========================

    fun actualizarUsuarioAsync(
        token: String,
        id: String,
        nombre: String,
        correo: String,
        password: String,
        rol: Rol,
        activo: Boolean,
        onResult: (ActualizarUsuarioResult) -> Unit
    ) {
        executor.execute {

            val result = actualizarUsuario(
                token = token,
                id = id,
                nombre = nombre,
                correo = correo,
                password = password,
                rol = rol,
                activo = activo
            )

            onResult(result)
        }
    }

    private fun actualizarUsuario(
        token: String,
        id: String,
        nombre: String,
        correo: String,
        password: String,
        rol: Rol,
        activo: Boolean
    ): ActualizarUsuarioResult {

        var connection: HttpURLConnection? = null

        return try {

            val usuarioId = id.toIntOrNull()

            if (usuarioId == null) {
                return ActualizarUsuarioResult.Error(
                    "El identificador del usuario no es válido."
                )
            }

            val url =
                "${ApiConfig.ADMIN_USUARIOS_URL}/$usuarioId"

            connection = (
                    URL(url)
                        .openConnection() as HttpURLConnection
                    ).apply {

                    requestMethod = "PUT"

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

            val json = JSONObject()
                .put("nombre", nombre.trim())
                .put("email", correo.trim())
                .put("tipo", rol.name)
                .put("activo", activo)

            /*
             * La contraseña es opcional.
             * Solo se envía si el administrador
             * escribió una nueva.
             */
            if (password.isNotBlank()) {
                json.put(
                    "password",
                    password
                )
            }

            OutputStreamWriter(
                connection.outputStream,
                StandardCharsets.UTF_8
            ).use { writer ->

                writer.write(json.toString())
                writer.flush()
            }

            val code = connection.responseCode

            val raw = if (code !in 200..299) {

                connection.errorStream
                    ?.let { readBody(it) }
                    .orEmpty()

            } else {
                ""
            }

            when (code) {

                204 ->
                    ActualizarUsuarioResult.Ok

                400 ->
                    ActualizarUsuarioResult.Error(
                        parseMensajeError(raw)
                            ?: "Los datos enviados no son válidos."
                    )

                401 ->
                    ActualizarUsuarioResult.Error(
                        "La sesión expiró. Inicia sesión nuevamente."
                    )

                403 ->
                    ActualizarUsuarioResult.Error(
                        "No tienes permisos para editar usuarios."
                    )

                404 ->
                    ActualizarUsuarioResult.Error(
                        "El usuario ya no existe."
                    )

                500 ->
                    ActualizarUsuarioResult.Error(
                        parseMensajeError(raw)
                            ?: "No se pudo actualizar el usuario."
                    )

                else ->
                    ActualizarUsuarioResult.Error(
                        "Error del servidor ($code)."
                    )
            }

        } catch (e: Exception) {

            ActualizarUsuarioResult.Error(
                "No se pudo conectar con la API."
            )

        } finally {

            connection?.disconnect()
        }
    }

    // =========================
// ACTIVAR / DESACTIVAR
// =========================

    fun toggleUsuarioAsync(
        token: String,
        id: String,
        onResult: (ToggleUsuarioResult) -> Unit
    ) {

        executor.execute {

            val result =
                toggleUsuario(
                    token,
                    id
                )

            onResult(result)
        }
    }

    private fun toggleUsuario(
        token: String,
        id: String
    ): ToggleUsuarioResult {

        val usuarioId =
            id.toIntOrNull()
                ?: return ToggleUsuarioResult.Error(
                    "El identificador del usuario no es válido."
                )

        val url =
            "${ApiConfig.ADMIN_USUARIOS_URL}/$usuarioId/toggle"

        return try {

            /*
             * PATCH necesita un RequestBody.
             * Nuestra API no necesita datos,
             * por eso enviamos un body vacío.
             */
            val emptyBody =
                ByteArray(0)
                    .toRequestBody(null)

            val request =
                Request.Builder()
                    .url(url)
                    .patch(emptyBody)
                    .addHeader(
                        "Authorization",
                        "Bearer $token"
                    )
                    .addHeader(
                        "Accept",
                        "application/json"
                    )
                    .build()

            httpClient
                .newCall(request)
                .execute()
                .use { response ->

                    when (response.code) {

                        204 ->
                            ToggleUsuarioResult.Ok

                        401 ->
                            ToggleUsuarioResult.Error(
                                "La sesión expiró. Inicia sesión nuevamente."
                            )

                        403 ->
                            ToggleUsuarioResult.Error(
                                "No tienes permisos para modificar usuarios."
                            )

                        404 ->
                            ToggleUsuarioResult.Error(
                                "El usuario ya no existe."
                            )

                        else ->
                            ToggleUsuarioResult.Error(
                                "No se pudo actualizar el estado (${response.code})."
                            )
                    }
                }

        } catch (e: Exception) {

            ToggleUsuarioResult.Error(
                "No se pudo conectar con la API."
            )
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