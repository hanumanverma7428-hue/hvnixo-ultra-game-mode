package com.example.service

import android.app.Activity
import android.os.Bundle
import android.widget.Toast

class GameModeShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val currentlyActive = GamingSessionStateHolder.state.value.isActive
        if (currentlyActive) {
            GamingSessionService.stopSession(applicationContext)
            Toast.makeText(applicationContext, "HVNIXO Game Mode stopped & restored", Toast.LENGTH_SHORT).show()
        } else {
            GamingSessionService.startSession(applicationContext, null, null)
            Toast.makeText(applicationContext, "HVNIXO Game Mode activated", Toast.LENGTH_SHORT).show()
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
