package com.example.ui.navigation

object Routes {
    const val LANGUAGE_SETUP = "language_setup"
    const val LANGUAGE_SETTINGS = "language_settings"
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val ESPORTS = "esports"
    const val TOOLS = "tools"
    const val VOICE_AUDIO = "voice_audio"
    const val PERFORMANCE = "performance"
    const val TELEMETRY_CHARTS = "telemetry_charts"
    const val OFFLINE_BOT = "offline_bot"
    const val SETTINGS = "settings"
    const val GAME_PROFILE = "game_profile/{packageName}"

    fun gameProfile(packageName: String): String =
        "game_profile/${android.net.Uri.encode(packageName)}"
}
