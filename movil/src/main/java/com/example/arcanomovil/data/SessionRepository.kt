package com.example.arcanomovil.data

import android.content.Context
import android.content.SharedPreferences
import com.example.arcanomovil.wear.WatchPendientesSync
import com.example.arcanomovil.wear.WatchSessionSync
import org.json.JSONObject

object SessionRepository {

    private const val PREFS = "arcano_session"
    private const val KEY = "sesion_json"

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null

    var sesion: SesionAuth? = null
        private set

    val usuarioActual: Usuario?
        get() = sesion?.usuario

    val accessToken: String?
        get() = sesion?.accessToken

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        sesion = leerPrefs()
        sincronizarWatch()
    }

    fun guardar(sesionAuth: SesionAuth) {
        sesion = sesionAuth
        guardarPrefs(sesionAuth)
        sincronizarWatch()
    }

    fun logout() {
        sesion = null
        prefs?.edit()?.remove(KEY)?.apply()
        sincronizarWatch()
    }

    private fun sincronizarWatch() {
        val context = appContext ?: return
        WatchSessionSync.publicar(context, sesion)
        if (sesion?.usuario?.rol == Rol.Operador) {
            WatchPendientesSync.sincronizar(context)
        } else {
            WatchPendientesSync.detener()
        }
    }

    private fun guardarPrefs(sesionAuth: SesionAuth) {
        val usuario = sesionAuth.usuario
        val json = JSONObject()
            .put("accessToken", sesionAuth.accessToken)
            .put("refreshToken", sesionAuth.refreshToken)
            .put("expiresIn", sesionAuth.expiresIn)
            .put(
                "usuario",
                JSONObject()
                    .put("id", usuario.id)
                    .put("nombre", usuario.nombre)
                    .put("correo", usuario.correo)
                    .put("rol", usuario.rol.name)
                    .put("activo", usuario.activo)
            )
        prefs?.edit()?.putString(KEY, json.toString())?.apply()
    }

    private fun leerPrefs(): SesionAuth? {
        val raw = prefs?.getString(KEY, null) ?: return null
        return try {
            val json = JSONObject(raw)
            val usuarioJson = json.getJSONObject("usuario")
            val rol = Rol.valueOf(usuarioJson.getString("rol"))
            SesionAuth(
                accessToken = json.getString("accessToken"),
                refreshToken = json.getString("refreshToken"),
                expiresIn = json.optInt("expiresIn", 1800),
                usuario = Usuario(
                    id = usuarioJson.getString("id"),
                    nombre = usuarioJson.getString("nombre"),
                    correo = usuarioJson.getString("correo"),
                    password = "",
                    rol = rol,
                    activo = usuarioJson.optBoolean("activo", true)
                )
            )
        } catch (_: Exception) {
            prefs?.edit()?.remove(KEY)?.apply()
            null
        }
    }
}
