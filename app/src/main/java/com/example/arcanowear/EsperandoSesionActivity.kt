package com.example.arcanowear

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.arcanowear.wear.WatchSessionWatcher

class EsperandoSesionActivity : AppCompatActivity() {

    private lateinit var watcher: WatchSessionWatcher

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_esperando_sesion)
        watcher = WatchSessionWatcher(this, requiereOperador = false)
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
