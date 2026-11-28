package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class GamingActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_STOP_AND_RESTORE -> HvnixoLifecycleController.stopEverything(context.applicationContext)
            ACTION_STOP_EVERYTHING -> HvnixoLifecycleController.stopEverything(context.applicationContext)
            ACTION_TOGGLE_ASSISTANT -> GamingSessionService.toggleAssistantPanel(context)
            ACTION_TOGGLE_TOUCH_SHIELD -> GamingSessionService.toggleTouchShield(context)
        }
    }

    companion object {
        const val ACTION_STOP_AND_RESTORE = "com.example.hvnixo.ACTION_STOP_AND_RESTORE"
        const val ACTION_STOP_EVERYTHING = "com.example.hvnixo.ACTION_STOP_EVERYTHING"
        const val ACTION_TOGGLE_ASSISTANT = "com.example.hvnixo.ACTION_TOGGLE_ASSISTANT"
        const val ACTION_TOGGLE_TOUCH_SHIELD = "com.example.hvnixo.ACTION_TOGGLE_TOUCH_SHIELD"
    }
}
