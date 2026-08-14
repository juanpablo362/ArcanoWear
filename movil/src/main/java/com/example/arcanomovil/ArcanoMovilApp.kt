package com.example.arcanomovil

import android.app.Application
import com.example.arcanomovil.data.SessionRepository

class ArcanoMovilApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SessionRepository.init(this)
    }
}
