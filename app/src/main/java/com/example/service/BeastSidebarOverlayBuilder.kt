package com.example.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.example.HvnixoApplication
import com.example.MainActivity
import com.example.R
import com.example.data.db.PerformanceProfile
import com.example.data.db.SidebarSide
import com.example.data.prefs.CustomShortcutAction
import com.example.data.prefs.GlobalSettingsState
import com.example.data.prefs.SidebarIconLayout
import com.example.data.prefs.SidebarShortcutCatalog
import com.example.i18n.LocaleContextHelper
import com.example.system.FloatingWindowBoundsConfig
import com.example.system.NativeLaunchMode
import com.example.system.PermissionHelper
import com.example.system.SmartGamePriorityEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

interface BeastSidebarCallbacks {
    fun getSettings(): GlobalSettingsState
    fun updateSettingsAsync(transform: (GlobalSettingsState) -> GlobalSettingsState, onDone: (GlobalSettingsState) -> Unit = {})
    fun onDismiss()
    fun onToggleBeastMode()
    fun onSelectPerformanceProfile(profile: PerformanceProfile)
    fun onToggleSessionOnOff()
    fun onToggleTouchShield()
    fun onOpenFloatingApps()
    fun onOpenVoiceChanger()
    fun onToggleTelemetryHud(enabled: Boolean)
    fun onToggleFpsOverlay(enabled: Boolean)
    fun onToggleAimCrosshair(enabled: Boolean)
    fun onStartGameWithProfile(packageName: String, displayName: String)
    fun onStopAllOverlays()
    fun onSetCountdownMinutes(minutes: Int?)
}

object BeastSidebarOverlayBuilder {

    private enum class SubDrawer {
        NONE,
        NETWORK,
        TIMER,
        BATTERY_PROTECTION,
        QUICK_LAUNCHER
    }

    fun build(
        context: Context,
        app: HvnixoApplication,
        scope: CoroutineScope,
        callbacks: BeastSidebarCallbacks
    ): Pair<FrameLayout, Job> {
        val metrics = context.resources.displayMetrics
        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels

        fun dp(v: Int): Int = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), metrics
        ).roundToInt()

        var settings = callbacks.getSettings()
        val side = settings.sidebarSide

        fun locCtx(): Context = LocaleContextHelper.localizedContext(context, settings.language)

        // Root full-screen tap-outside backdrop
        val backdrop = FrameLayout(context).apply {
            setBackgroundColor(Color.parseColor("#4404070E"))
            setOnClickListener { callbacks.onDismiss() }
        }

        // Responsive card container holding glass background, particles layer, and content
        val cardFrame = FrameLayout(context).apply {
            isClickable = true
            elevation = dp(18).toFloat()
            clipChildren = true
            clipToOutline = true
        }

        val particlesView = BeastParticlesView(context)
        cardFrame.addView(
            particlesView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        val rootCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(10))
        }
        cardFrame.addView(
            rootCol,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )

        // Swipe outward to dismiss
        var downX = 0f
        cardFrame.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val outward = if (side == SidebarSide.LEFT) -dx else dx
                    if (outward > dp(56)) {
                        callbacks.onDismiss()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        // Compute dynamic theme colors (Black Glass + Neon, or Crimson Red/Black when Beast Mode active)
        fun activeColors(isBeast: Boolean, s: GlobalSettingsState): Triple<Int, Int, Int> {
            val accent = if (isBeast) {
                Color.parseColor("#FF1E3C")
            } else {
                Color.parseColor(s.sidebarNeonColor.hex)
            }
            val secondary = if (isBeast) {
                Color.parseColor("#FF6B81")
            } else {
                Color.parseColor(s.sidebarNeonColor.secondaryHex)
            }
            val baseBg = if (isBeast) {
                Color.parseColor("#0B0407")
            } else {
                Color.parseColor(s.sidebarThemeStyle.bgHex)
            }
            val alphaInt = (s.sidebarOpacity.coerceIn(0.40f, 1.0f) * 255f).roundToInt().coerceIn(105, 255)
            val glassBg = ColorUtils.setAlphaComponent(baseBg, alphaInt)
            return Triple(accent, secondary, glassBg)
        }

        // ===== 1. HEADER: Brand + Master Heart/Emblem Button + Session + App + Close =====
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val heartEmblem = BeastHeartEmblemView(context).apply {
            contentDescription = "Toggle HVNIXO Beast Mode"
            setOnClickListener {
                if (settings.sidebarAnimationIntensity > 0.1f) {
                    animate().scaleX(1.16f).scaleY(1.16f).setDuration(120L).withEndAction {
                        animate().scaleX(1f).scaleY(1f).setInterpolator(OvershootInterpolator()).setDuration(220L).start()
                    }.start()
                }
                callbacks.onToggleBeastMode()
            }
        }

        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(8)
                marginEnd = dp(4)
            }
        }
        val titleTv = TextView(context).apply {
            text = "HVNIXO BEAST"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        val subtitleTv = TextView(context).apply {
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
        }
        titleCol.addView(titleTv)
        titleCol.addView(subtitleTv)

        val focusToggleBtn = Button(context).apply {
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setPadding(dp(9), dp(3), dp(9), dp(3))
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            setOnClickListener { callbacks.onToggleSessionOnOff() }
        }

        val openAppBtn = Button(context).apply {
            text = "App"
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(dp(8), dp(3), dp(8), dp(3))
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#22FFFFFF"))
            }
            setOnClickListener {
                callbacks.onDismiss()
                val intent = Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                context.startActivity(intent)
            }
        }

        val closeBtn = Button(context).apply {
            text = "✕"
            setTextColor(Color.parseColor("#CBD5E1"))
            setBackgroundColor(Color.TRANSPARENT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            minWidth = dp(28)
            minimumWidth = dp(28)
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(4), dp(2), dp(4), dp(2))
            setOnClickListener { callbacks.onDismiss() }
        }

        headerRow.addView(heartEmblem, LinearLayout.LayoutParams(dp(44), dp(44)))
        headerRow.addView(titleCol)
        headerRow.addView(focusToggleBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(28)).apply { marginEnd = dp(4) })
        headerRow.addView(openAppBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(28)).apply { marginEnd = dp(2) })
        headerRow.addView(closeBtn)
        rootCol.addView(headerRow)

        // Animated BEAST MODE ACTIVATED banner
        val beastBannerTv = TextView(context).apply {
            text = "♥ BEAST MODE ACTIVATED • PRIORITY ENGINE ON"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.05f
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#55FF1E3C"))
                setStroke(dp(1), Color.parseColor("#FF1E3C"))
            }
            visibility = View.GONE
        }
        rootCol.addView(
            beastBannerTv,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            }
        )

        // Thermal / Low Battery Protection Warning Strip
        val protectionWarningTv = TextView(context).apply {
            setTextColor(Color.parseColor("#FDE68A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(9).toFloat()
                setColor(Color.parseColor("#40F59E0B"))
                setStroke(dp(1), Color.parseColor("#F59E0B"))
            }
            visibility = View.GONE
        }
        rootCol.addView(
            protectionWarningTv,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(5)
            }
        )

        // Scrollable Body inside Glass Card
        val maxScrollH = (screenHeight * 0.72f).roundToInt().coerceAtLeast(dp(280))
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
        }
        val bodyCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(bodyCol)
        rootCol.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
                height = maxScrollH
            }
        )

        // ===== 2. TOP CIRCULAR CPU & GPU METERS =====
        val metersRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(4))
        }
        val cpuMeter = CircularNeonMeterView(context, "CPU")
        val gpuMeter = CircularNeonMeterView(context, "GPU")
        val meterHeight = dp(104)
        metersRow.addView(cpuMeter, LinearLayout.LayoutParams(0, meterHeight, 1f).apply { marginEnd = dp(6) })
        metersRow.addView(gpuMeter, LinearLayout.LayoutParams(0, meterHeight, 1f))
        bodyCol.addView(metersRow)

        // 6 Mini Telemetry Metrics below meters (Duration, Battery, Temp, Avail RAM, Ping, Profile)
        fun createStatBox(lbl: String): Pair<LinearLayout, TextView> {
            val box = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(5), dp(4), dp(5))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#18FFFFFF"))
                    setStroke(dp(1), Color.parseColor("#1EFFFFFF"))
                }
            }
            val l = TextView(context).apply {
                text = lbl
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.8f)
                maxLines = 1
            }
            val v = TextView(context).apply {
                text = "--"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                maxLines = 1
            }
            box.addView(l)
            box.addView(v)
            return box to v
        }

        val statRow1 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val statDuration = createStatBox("SESSION")
        val statBattery = createStatBox("BATTERY")
        val statTemp = createStatBox("TEMP")
        statRow1.addView(statDuration.first, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })
        statRow1.addView(statBattery.first, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })
        statRow1.addView(statTemp.first, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        bodyCol.addView(statRow1, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(4) })

        val statRow2 = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val statRam = createStatBox("AVAIL RAM")
        val statPing = createStatBox("LATENCY")
        val statProfile = createStatBox("PROFILE")
        statRow2.addView(statRam.first, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })
        statRow2.addView(statPing.first, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })
        statRow2.addView(statProfile.first, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        bodyCol.addView(statRow2, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8) })

        // ===== 3. THREE PERFORMANCE MODE BUTTONS =====
        val modesRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val btnBattery = Button(context)
        val btnBalanced = Button(context)
        val btnBeastBoost = Button(context)

        fun styleModeButton(btn: Button, label: String, selected: Boolean, accentColor: Int) {
            btn.text = label
            btn.isAllCaps = false
            btn.minHeight = 0
            btn.minimumHeight = 0
            btn.minWidth = 0
            btn.minimumWidth = 0
            btn.setPadding(dp(4), dp(6), dp(4), dp(6))
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f)
            btn.typeface = Typeface.create(Typeface.DEFAULT, if (selected) Typeface.BOLD else Typeface.NORMAL)
            btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#CBD5E1"))
            btn.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(11).toFloat()
                setColor(if (selected) ColorUtils.setAlphaComponent(accentColor, 200) else Color.parseColor("#18FFFFFF"))
                setStroke(dp(1), if (selected) accentColor else Color.parseColor("#28FFFFFF"))
            }
        }

        fun selectModeAnimated(btn: Button, profile: PerformanceProfile) {
            if (settings.sidebarAnimationIntensity > 0.1f) {
                btn.animate().scaleX(1.06f).scaleY(1.06f).setDuration(90L).withEndAction {
                    btn.animate().scaleX(1f).scaleY(1f).setDuration(150L).start()
                }.start()
            }
            callbacks.onSelectPerformanceProfile(profile)
        }

        btnBattery.setOnClickListener { selectModeAnimated(btnBattery, PerformanceProfile.BATTERY) }
        btnBalanced.setOnClickListener { selectModeAnimated(btnBalanced, PerformanceProfile.BALANCED) }
        btnBeastBoost.setOnClickListener { selectModeAnimated(btnBeastBoost, PerformanceProfile.PERFORMANCE) }

        modesRow.addView(btnBattery, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(4) })
        modesRow.addView(btnBalanced, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(4) })
        modesRow.addView(btnBeastBoost, LinearLayout.LayoutParams(0, dp(34), 1f))
        bodyCol.addView(modesRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(7) })

        // ===== 4. SMART GAME PRIORITY ENGINE & LEGITIMATE MEMORY ACTION BAR =====
        val priorityRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val boostActionBtn = Button(context).apply {
            text = "⚡ SMART BOOST"
            isAllCaps = false
            minHeight = 0
            minimumHeight = 0
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val appSettingsBtn = Button(context).apply {
            text = "App Mgmt"
            isAllCaps = false
            minHeight = 0
            minimumHeight = 0
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(11).toFloat()
                setColor(Color.parseColor("#20FFFFFF"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            setOnClickListener {
                callbacks.onDismiss()
                SmartGamePriorityEngine.openAndroidAppManagementSettings(context)
            }
        }
        priorityRow.addView(boostActionBtn, LinearLayout.LayoutParams(0, dp(35), 1.5f).apply { marginEnd = dp(5) })
        priorityRow.addView(appSettingsBtn, LinearLayout.LayoutParams(0, dp(35), 1f))
        bodyCol.addView(priorityRow)

        val priorityNoteTv = TextView(context).apply {
            text = "Legitimate Android memory & priority engine ready"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.8f)
            setPadding(dp(2), dp(3), dp(2), dp(6))
        }
        bodyCol.addView(priorityNoteTv)

        boostActionBtn.setOnClickListener {
            boostActionBtn.text = "Trimming..."
            scope.launch {
                val s = GamingSessionStateHolder.state.value
                val rep = app.smartGamePriorityEngine.runPriorityOptimization(
                    activeGamePackage = s.activeGamePackage,
                    activeGameName = s.activeGameName,
                    beastModeActive = true
                )
                boostActionBtn.text = "⚡ TRIMMED (${rep.processesTrimSignaled})"
                priorityNoteTv.text = rep.statusSummary
            }
        }

        // ===== 5. EXPANDABLE SUB-DRAWER (Network / Timer / Battery / Quick Launcher) =====
        var activeDrawer = SubDrawer.NONE
        var continuousPingMonitoring = false

        val drawerCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor("#22000000"))
                setStroke(dp(1), Color.parseColor("#38FFFFFF"))
            }
        }
        bodyCol.addView(
            drawerCard,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        )

        var pingGraphViewRef: PingHistoryGraphView? = null
        var netStatsTvRef: TextView? = null
        var timerStatsTvRef: TextView? = null
        var batteryStatsTvRef: TextView? = null

        fun renderSubDrawer(drawer: SubDrawer, accentColor: Int) {
            activeDrawer = drawer
            drawerCard.removeAllViews()
            pingGraphViewRef = null
            netStatsTvRef = null
            timerStatsTvRef = null
            batteryStatsTvRef = null
            if (drawer == SubDrawer.NONE) {
                drawerCard.visibility = View.GONE
                return
            }
            drawerCard.visibility = View.VISIBLE

            val dHead = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val dTitle = TextView(context).apply {
                text = when (drawer) {
                    SubDrawer.NETWORK -> "SMART NETWORK MONITOR"
                    SubDrawer.TIMER -> "GAMING SESSION TIMER"
                    SubDrawer.BATTERY_PROTECTION -> "BATTERY & THERMAL PROTECTION"
                    SubDrawer.QUICK_LAUNCHER -> "QUICK APP LAUNCHER"
                    SubDrawer.NONE -> ""
                }
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val dClose = Button(context).apply {
                text = "Hide"
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setTextColor(Color.parseColor("#CBD5E1"))
                setBackgroundColor(Color.TRANSPARENT)
                minHeight = 0
                minimumHeight = 0
                minWidth = 0
                minimumWidth = 0
                setOnClickListener {
                    continuousPingMonitoring = false
                    renderSubDrawer(SubDrawer.NONE, accentColor)
                }
            }
            dHead.addView(dTitle)
            dHead.addView(dClose)
            drawerCard.addView(dHead)

            when (drawer) {
                SubDrawer.NETWORK -> {
                    val infoTv = TextView(context).apply {
                        setTextColor(Color.parseColor("#CBD5E1"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        setPadding(0, dp(4), 0, dp(4))
                    }
                    netStatsTvRef = infoTv
                    drawerCard.addView(infoTv)

                    val graph = PingHistoryGraphView(context)
                    pingGraphViewRef = graph
                    drawerCard.addView(graph, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(48)).apply {
                        bottomMargin = dp(6)
                    })

                    val netBtnRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                    val pingBtn = Button(context).apply {
                        text = "Run Live Ping"
                        isAllCaps = false
                        minHeight = 0
                        minimumHeight = 0
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        setTextColor(Color.WHITE)
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(9).toFloat()
                            setColor(accentColor)
                        }
                        setOnClickListener {
                            text = "Pinging..."
                            scope.launch {
                                app.telemetryMonitor.runLatencyPing()
                                text = "Run Live Ping"
                            }
                        }
                    }
                    val monitorBtn = Button(context).apply {
                        text = if (continuousPingMonitoring) "Live Mon: ON" else "Live Mon: OFF"
                        isAllCaps = false
                        minHeight = 0
                        minimumHeight = 0
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        setTextColor(Color.WHITE)
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(9).toFloat()
                            setColor(if (continuousPingMonitoring) Color.parseColor("#059669") else Color.parseColor("#33FFFFFF"))
                        }
                        setOnClickListener {
                            continuousPingMonitoring = !continuousPingMonitoring
                            text = if (continuousPingMonitoring) "Live Mon: ON" else "Live Mon: OFF"
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = dp(9).toFloat()
                                setColor(if (continuousPingMonitoring) Color.parseColor("#059669") else Color.parseColor("#33FFFFFF"))
                            }
                        }
                    }
                    netBtnRow.addView(pingBtn, LinearLayout.LayoutParams(0, dp(30), 1f).apply { marginEnd = dp(5) })
                    netBtnRow.addView(monitorBtn, LinearLayout.LayoutParams(0, dp(30), 1f))
                    drawerCard.addView(netBtnRow)

                    val honestNet = TextView(context).apply {
                        text = "Measures genuine TCP latency & signal; no fake ping spoofing."
                        setTextColor(Color.parseColor("#94A3B8"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.2f)
                        setPadding(0, dp(4), 0, 0)
                    }
                    drawerCard.addView(honestNet)
                }

                SubDrawer.TIMER -> {
                    val tInfo = TextView(context).apply {
                        setTextColor(Color.parseColor("#CBD5E1"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.8f)
                        setPadding(0, dp(4), 0, dp(6))
                    }
                    timerStatsTvRef = tInfo
                    drawerCard.addView(tInfo)

                    val timerRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                    listOf(15 to "15m", 30 to "30m", 45 to "45m", 0 to "Off").forEachIndexed { idx, (mins, lbl) ->
                        val b = Button(context).apply {
                            text = lbl
                            isAllCaps = false
                            minHeight = 0
                            minimumHeight = 0
                            minWidth = 0
                            minimumWidth = 0
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f)
                            setTextColor(Color.WHITE)
                            background = GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = dp(8).toFloat()
                                setColor(Color.parseColor("#28FFFFFF"))
                            }
                            setOnClickListener {
                                callbacks.onSetCountdownMinutes(if (mins > 0) mins else null)
                            }
                        }
                        timerRow.addView(
                            b,
                            LinearLayout.LayoutParams(0, dp(28), 1f).apply {
                                if (idx < 3) marginEnd = dp(4)
                            }
                        )
                    }
                    drawerCard.addView(timerRow)
                }

                SubDrawer.BATTERY_PROTECTION -> {
                    val bInfo = TextView(context).apply {
                        setTextColor(Color.parseColor("#CBD5E1"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        setPadding(0, dp(4), 0, dp(6))
                    }
                    batteryStatsTvRef = bInfo
                    drawerCard.addView(bInfo)

                    val restoreBtn = Button(context).apply {
                        text = if (settings.autoRestoreProfileOnExit) "Auto-Restore Profile: ON" else "Auto-Restore Profile: OFF"
                        isAllCaps = false
                        minHeight = 0
                        minimumHeight = 0
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        setTextColor(Color.WHITE)
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(9).toFloat()
                            setColor(if (settings.autoRestoreProfileOnExit) Color.parseColor("#059669") else Color.parseColor("#33FFFFFF"))
                        }
                        setOnClickListener {
                            callbacks.updateSettingsAsync({ it.copy(autoRestoreProfileOnExit = !it.autoRestoreProfileOnExit) }) { upd ->
                                settings = upd
                                text = if (upd.autoRestoreProfileOnExit) "Auto-Restore Profile: ON" else "Auto-Restore Profile: OFF"
                                background = GradientDrawable().apply {
                                    shape = GradientDrawable.RECTANGLE
                                    cornerRadius = dp(9).toFloat()
                                    setColor(if (upd.autoRestoreProfileOnExit) Color.parseColor("#059669") else Color.parseColor("#33FFFFFF"))
                                }
                            }
                        }
                    }
                    drawerCard.addView(restoreBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(30)))
                }

                SubDrawer.QUICK_LAUNCHER -> {
                    val appsGrid = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(0, dp(4), 0, 0)
                    }
                    drawerCard.addView(appsGrid)
                    scope.launch(Dispatchers.IO) {
                        val games = app.repository.getAllGameProfilesOnce().take(4)
                        val installed = app.gameDetector.scanLaunchableApps()
                        val favs = installed.filter { settings.floatingAppsPackages.contains(it.packageName) }.take(4)
                        val combined = (games.map { it.packageName to it.displayName } + favs.map { it.packageName to it.displayName })
                            .distinctBy { it.first }
                            .take(6)
                        launch(Dispatchers.Main) {
                            appsGrid.removeAllViews()
                            if (combined.isEmpty()) {
                                val emptyTv = TextView(context).apply {
                                    text = "No pinned games or favourite apps yet."
                                    setTextColor(Color.parseColor("#94A3B8"))
                                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                }
                                appsGrid.addView(emptyTv)
                            } else {
                                combined.chunked(2).forEach { pair ->
                                    val r = LinearLayout(context).apply {
                                        orientation = LinearLayout.HORIZONTAL
                                        setPadding(0, dp(2), 0, dp(2))
                                    }
                                    pair.forEachIndexed { idx, (pkg, name) ->
                                        val chip = LinearLayout(context).apply {
                                            orientation = LinearLayout.HORIZONTAL
                                            gravity = Gravity.CENTER_VERTICAL
                                            setPadding(dp(6), dp(5), dp(6), dp(5))
                                            background = GradientDrawable().apply {
                                                shape = GradientDrawable.RECTANGLE
                                                cornerRadius = dp(10).toFloat()
                                                setColor(Color.parseColor("#24FFFFFF"))
                                            }
                                            setOnClickListener {
                                                callbacks.onDismiss()
                                                callbacks.onStartGameWithProfile(pkg, name)
                                                app.gameDetector.launchPackage(pkg)
                                            }
                                        }
                                        val iv = ImageView(context).apply {
                                            setImageDrawable(app.gameDetector.loadAppIconDrawable(pkg))
                                        }
                                        val tv = TextView(context).apply {
                                            text = name
                                            setTextColor(Color.WHITE)
                                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                                            maxLines = 1
                                            setPadding(dp(6), 0, 0, 0)
                                        }
                                        chip.addView(iv, LinearLayout.LayoutParams(dp(20), dp(20)))
                                        chip.addView(tv)
                                        r.addView(chip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                                            if (idx == 0 && pair.size > 1) marginEnd = dp(4)
                                        })
                                    }
                                    appsGrid.addView(r)
                                }
                            }
                        }
                    }
                }

                SubDrawer.NONE -> {}
            }
        }

        // ===== 6. BRIGHTNESS QUICK SLIDER =====
        val brightRow = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(2), dp(2), dp(6))
        }
        val brightLabel = TextView(context).apply {
            text = "${locCtx().getString(R.string.assistant_brightness_label)}: ${settings.lockedBrightnessPercent}%"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.2f)
        }
        val brightSeek = SeekBar(context).apply {
            max = 95
            progress = (settings.lockedBrightnessPercent - 5).coerceIn(0, 95)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val pct = p + 5
                    brightLabel.text = "${locCtx().getString(R.string.assistant_brightness_label)}: $pct%"
                    if (fromUser) app.systemSettingsController.setSystemBrightnessNow(pct)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val pct = (sb?.progress ?: 70) + 5
                    callbacks.updateSettingsAsync({ it.copy(brightnessLockEnabled = true, lockedBrightnessPercent = pct) }) {
                        settings = it
                    }
                }
            })
        }
        brightRow.addView(brightLabel)
        brightRow.addView(brightSeek)

        // ===== 7. ALL 16 ADVANCED GAMING SHORTCUTS (CUSTOMIZABLE LAYOUT & VISIBILITY) =====
        val shortcutsLabel = TextView(context).apply {
            text = "TACTICAL SHORTCUTS"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(dp(2), dp(2), 0, dp(4))
        }
        bodyCol.addView(shortcutsLabel)

        val shortcutsContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        bodyCol.addView(shortcutsContainer)
        bodyCol.addView(brightRow)

        data class ShortcutSpec(
            val id: String,
            val iconGlyph: String,
            val label: String,
            val isActive: Boolean,
            val onClick: () -> Unit
        )

        fun buildShortcutSpecs(): List<ShortcutSpec> {
            val s = settings
            val session = GamingSessionStateHolder.state.value
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val dndOn = if (PermissionHelper.hasDndPolicyPermission(context) && nm != null) {
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            } else {
                s.blockNotifications
            }

            val allSpecs = listOf(
                ShortcutSpec(SidebarShortcutCatalog.CALLS, "📞", "Calls", s.silenceCalls) {
                    callbacks.updateSettingsAsync({ it.copy(silenceCalls = !it.silenceCalls) }) { upd ->
                        settings = upd
                        if (GamingSessionStateHolder.state.value.isActive) {
                            app.systemSettingsController.applyGamingSettings(upd)
                        }
                    }
                },
                ShortcutSpec(SidebarShortcutCatalog.BLOCK_NOTIFS, "🔕", "Alerts", s.blockNotifications) {
                    callbacks.updateSettingsAsync({
                        val next = !it.blockNotifications
                        it.copy(blockNotifications = next, blockFloatingNotifications = next)
                    }) { upd ->
                        settings = upd
                        if (GamingSessionStateHolder.state.value.isActive) {
                            app.systemSettingsController.applyGamingSettings(upd)
                        }
                    }
                },
                ShortcutSpec(SidebarShortcutCatalog.BRIGHTNESS_LOCK, "☀", "Bright", s.brightnessLockEnabled) {
                    callbacks.updateSettingsAsync({ it.copy(brightnessLockEnabled = !it.brightnessLockEnabled) }) { upd ->
                        settings = upd
                        if (upd.brightnessLockEnabled) {
                            app.systemSettingsController.setSystemBrightnessNow(upd.lockedBrightnessPercent)
                        }
                    }
                },
                ShortcutSpec(SidebarShortcutCatalog.SCREEN_LOCK, "🔒", "Lock", session.touchShieldActive) {
                    callbacks.onDismiss()
                    callbacks.onToggleTouchShield()
                },
                ShortcutSpec(SidebarShortcutCatalog.SCREENSHOT, "📸", "Shot", false) {
                    callbacks.onDismiss()
                    ScreenCaptureActivity.launchForScreenshot(context.applicationContext)
                },
                ShortcutSpec(SidebarShortcutCatalog.SCREEN_RECORD, "🎥", if (session.isScreenRecording) "Stop" else "Rec", session.isScreenRecording) {
                    callbacks.onDismiss()
                    if (GamingSessionStateHolder.state.value.isScreenRecording) {
                        ScreenCaptureService.stopRecording(context.applicationContext)
                    } else {
                        ScreenCaptureActivity.launchForRecording(context.applicationContext)
                    }
                },
                ShortcutSpec(SidebarShortcutCatalog.VOICE_CHANGER, "🎙", "Voice", session.activeVoicePreset.name != "ORIGINAL") {
                    callbacks.onOpenVoiceChanger()
                },
                ShortcutSpec(SidebarShortcutCatalog.FLOATING_APPS, "⧉", "Float", session.floatingMiniAppOpen) {
                    callbacks.onOpenFloatingApps()
                },
                ShortcutSpec(SidebarShortcutCatalog.FLOATING_BROWSER, "🌐", "Browser", false) {
                    val browser = app.gameDetector.findDefaultBrowserPackage()
                    if (browser == null) {
                        priorityNoteTv.text = "No installed Android browser found."
                    } else {
                        val bounds = FloatingWindowBoundsConfig(
                            xDp = s.floatingWindowX,
                            yDp = s.floatingWindowY,
                            widthDp = s.floatingWindowWidthDp,
                            heightDp = s.floatingWindowHeightDp,
                            opacity = s.floatingWindowOpacity,
                            preferSplitScreen = s.floatingPreferSplitScreen
                        )
                        val mode = if (s.floatingPreferSplitScreen) NativeLaunchMode.SPLIT_SCREEN else NativeLaunchMode.AUTO_FLOATING
                        when (app.floatingAppsManager.launchApp(browser.packageName, browser.displayName, bounds, mode)) {
                            is com.example.system.FloatingLaunchOutcome.UnsupportedFallback -> {
                                // Native full-screen fallback so real browser always opens cleanly (never WebView)
                                app.floatingAppsManager.launchFullScreen(browser.packageName, browser.displayName)
                            }
                            else -> Unit
                        }
                        callbacks.onDismiss()
                    }
                },
                ShortcutSpec(SidebarShortcutCatalog.QUICK_LAUNCHER, "🚀", "Apps", activeDrawer == SubDrawer.QUICK_LAUNCHER) {
                    val (accent, _, _) = activeColors(GamingSessionStateHolder.state.value.beastModeActive, settings)
                    renderSubDrawer(if (activeDrawer == SubDrawer.QUICK_LAUNCHER) SubDrawer.NONE else SubDrawer.QUICK_LAUNCHER, accent)
                },
                ShortcutSpec(SidebarShortcutCatalog.NETWORK_MONITOR, "📶", "Net", activeDrawer == SubDrawer.NETWORK) {
                    val (accent, _, _) = activeColors(GamingSessionStateHolder.state.value.beastModeActive, settings)
                    val next = if (activeDrawer == SubDrawer.NETWORK) SubDrawer.NONE else SubDrawer.NETWORK
                    if (next == SubDrawer.NONE) continuousPingMonitoring = false
                    renderSubDrawer(next, accent)
                },
                ShortcutSpec(SidebarShortcutCatalog.GAMING_TIMER, "⏱", "Timer", activeDrawer == SubDrawer.TIMER || session.gamingCountdownRemainingSec != null) {
                    val (accent, _, _) = activeColors(GamingSessionStateHolder.state.value.beastModeActive, settings)
                    renderSubDrawer(if (activeDrawer == SubDrawer.TIMER) SubDrawer.NONE else SubDrawer.TIMER, accent)
                },
                ShortcutSpec(SidebarShortcutCatalog.DND_MODE, "🌙", "DND", dndOn) {
                    if (!PermissionHelper.hasDndPolicyPermission(context)) {
                        callbacks.onDismiss()
                        PermissionHelper.openDndPolicySettings(context)
                    } else if (nm != null) {
                        val enable = nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
                        runCatching {
                            nm.setInterruptionFilter(
                                if (enable) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                                else NotificationManager.INTERRUPTION_FILTER_ALL
                            )
                        }
                        callbacks.updateSettingsAsync({ it.copy(blockNotifications = enable) }) {
                            settings = it
                        }
                    }
                },
                ShortcutSpec(SidebarShortcutCatalog.BATTERY_MONITOR, "🔋", "Batt", activeDrawer == SubDrawer.BATTERY_PROTECTION) {
                    val (accent, _, _) = activeColors(GamingSessionStateHolder.state.value.beastModeActive, settings)
                    renderSubDrawer(if (activeDrawer == SubDrawer.BATTERY_PROTECTION) SubDrawer.NONE else SubDrawer.BATTERY_PROTECTION, accent)
                },
                ShortcutSpec(SidebarShortcutCatalog.PERF_MONITOR, "📈", "HUD", s.telemetryHudEnabled || s.fpsOverlayEnabled) {
                    val next = !(s.telemetryHudEnabled || s.fpsOverlayEnabled)
                    callbacks.onToggleTelemetryHud(next)
                    callbacks.onToggleFpsOverlay(next)
                },
                ShortcutSpec(SidebarShortcutCatalog.CUSTOM_SHORTCUT, "★", s.customShortcutLabel.take(7), false) {
                    when (s.customShortcutAction) {
                        CustomShortcutAction.TOGGLE_AIM_CROSSHAIR -> callbacks.onToggleAimCrosshair(!s.aimCrosshairEnabled)
                        CustomShortcutAction.TOGGLE_FPS_COUNTER -> callbacks.onToggleFpsOverlay(!s.fpsOverlayEnabled)
                        CustomShortcutAction.TOGGLE_TELEMETRY_HUD -> callbacks.onToggleTelemetryHud(!s.telemetryHudEnabled)
                        CustomShortcutAction.OPEN_APP_MANAGEMENT -> {
                            callbacks.onDismiss()
                            SmartGamePriorityEngine.openAndroidAppManagementSettings(context)
                        }
                        CustomShortcutAction.RUN_SMART_BOOST -> boostActionBtn.performClick()
                        CustomShortcutAction.LAUNCH_APP -> {
                            val pkg = s.customShortcutPackage
                            if (!pkg.isNullOrBlank() && app.gameDetector.isPackageInstalled(pkg)) {
                                callbacks.onDismiss()
                                app.gameDetector.launchPackage(pkg)
                            } else {
                                priorityNoteTv.text = "Select a Custom App in Sidebar Customization."
                            }
                        }
                    }
                }
            )
            return allSpecs.filter { s.enabledSidebarShortcuts.contains(it.id) }
        }

        fun renderShortcuts(accentColor: Int) {
            shortcutsContainer.removeAllViews()
            val specs = buildShortcutSpecs()
            val layoutMode = settings.sidebarIconLayout
            if (layoutMode == SidebarIconLayout.LIST_ROWS) {
                specs.forEach { spec ->
                    val btn = Button(context).apply {
                        text = "${spec.iconGlyph}  ${spec.label}"
                        isAllCaps = false
                        gravity = Gravity.START or Gravity.CENTER_VERTICAL
                        minHeight = 0
                        minimumHeight = 0
                        setPadding(dp(10), dp(6), dp(10), dp(6))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        setTextColor(if (spec.isActive) Color.WHITE else Color.parseColor("#CBD5E1"))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(10).toFloat()
                            setColor(if (spec.isActive) ColorUtils.setAlphaComponent(accentColor, 185) else Color.parseColor("#16FFFFFF"))
                            setStroke(dp(1), if (spec.isActive) accentColor else Color.parseColor("#24FFFFFF"))
                        }
                        setOnClickListener { spec.onClick() }
                    }
                    shortcutsContainer.addView(
                        btn,
                        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)).apply {
                            bottomMargin = dp(4)
                        }
                    )
                }
            } else {
                val cols = if (layoutMode == SidebarIconLayout.COMPACT_3_COL) 3 else 4
                specs.chunked(cols).forEach { rowItems ->
                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(0, dp(2), 0, dp(2))
                    }
                    for (idx in 0 until cols) {
                        val spec = rowItems.getOrNull(idx)
                        if (spec != null) {
                            val tile = LinearLayout(context).apply {
                                orientation = LinearLayout.VERTICAL
                                gravity = Gravity.CENTER
                                setPadding(dp(3), dp(6), dp(3), dp(6))
                                background = GradientDrawable().apply {
                                    shape = GradientDrawable.RECTANGLE
                                    cornerRadius = dp(11).toFloat()
                                    setColor(if (spec.isActive) ColorUtils.setAlphaComponent(accentColor, 175) else Color.parseColor("#16FFFFFF"))
                                    setStroke(dp(1), if (spec.isActive) accentColor else Color.parseColor("#22FFFFFF"))
                                }
                                setOnClickListener {
                                    if (settings.sidebarAnimationIntensity > 0.1f) {
                                        animate().scaleX(0.92f).scaleY(0.92f).setDuration(70L).withEndAction {
                                            animate().scaleX(1f).scaleY(1f).setDuration(110L).start()
                                        }.start()
                                    }
                                    spec.onClick()
                                }
                            }
                            val gTv = TextView(context).apply {
                                text = spec.iconGlyph
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                                gravity = Gravity.CENTER
                            }
                            val lTv = TextView(context).apply {
                                text = spec.label
                                setTextColor(if (spec.isActive) Color.WHITE else Color.parseColor("#CBD5E1"))
                                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.2f)
                                typeface = Typeface.create(Typeface.DEFAULT, if (spec.isActive) Typeface.BOLD else Typeface.NORMAL)
                                gravity = Gravity.CENTER
                                maxLines = 1
                            }
                            tile.addView(gTv)
                            tile.addView(lTv)
                            row.addView(tile, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                                if (idx < cols - 1) marginEnd = dp(4)
                            })
                        } else {
                            row.addView(View(context), LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                                if (idx < cols - 1) marginEnd = dp(4)
                            })
                        }
                    }
                    shortcutsContainer.addView(row)
                }
            }
        }

        // Bottom Exit Overlays Button
        val stopAllBtn = Button(context).apply {
            text = "⏻ ${locCtx().getString(R.string.assistant_exit_overlays)}"
            isAllCaps = false
            minHeight = 0
            minimumHeight = 0
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            setTextColor(Color.parseColor("#FCA5A5"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(11).toFloat()
                setColor(Color.parseColor("#22EF4444"))
                setStroke(dp(1), Color.parseColor("#55EF4444"))
            }
            setOnClickListener {
                callbacks.onDismiss()
                callbacks.onStopAllOverlays()
            }
        }
        bodyCol.addView(
            stopAllBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)).apply {
                topMargin = dp(4)
            }
        )

        // ===== LIVE REFRESH FUNCTION =====
        var lastRenderedSignature = ""

        fun refreshAllUi() {
            settings = callbacks.getSettings()
            val s = GamingSessionStateHolder.state.value
            val tel = app.telemetryMonitor.telemetry.value
            val isBeast = s.beastModeActive
            val (accent, secondary, glassBg) = activeColors(isBeast, settings)

            cardFrame.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(glassBg)
                setStroke(dp(if (isBeast) 2 else 1), ColorUtils.setAlphaComponent(accent, if (isBeast) 235 else 155))
            }

            particlesView.setParticleState(
                isActive = isBeast,
                animIntensity = settings.sidebarAnimationIntensity
            )

            heartEmblem.configure(
                isBeastActive = isBeast,
                idleNeon = Color.parseColor(settings.sidebarNeonColor.hex),
                heartbeat = settings.sidebarHeartbeatEnabled,
                activationEffect = settings.beastActivationEffect,
                intensity = settings.sidebarAnimationIntensity
            )

            titleTv.text = if (isBeast) "HVNIXO ♥ BEAST" else "HVNIXO CONTROL"
            titleTv.setTextColor(if (isBeast) Color.parseColor("#FF4D6D") else Color.WHITE)

            val mins = s.elapsedSeconds / 60
            val secs = s.elapsedSeconds % 60
            subtitleTv.text = when {
                isBeast -> "${s.activeGameName} • BEAST ACTIVE"
                s.isActive -> "${s.activeGameName} • %02d:%02d".format(Locale.US, mins, secs)
                else -> "Swipe edge • Tap heart for Beast Mode"
            }

            beastBannerTv.visibility = if (isBeast) View.VISIBLE else View.GONE
            if (isBeast && s.lastPriorityNote != null) {
                priorityNoteTv.text = s.lastPriorityNote
            }

            // Thermal / Low Battery Protection banner
            val (thermWarn, battWarn, recs) = app.smartGamePriorityEngine.evaluateProtectionWarnings(tel)
            val warnCombined = listOfNotNull(thermWarn, battWarn).joinToString(" • ")
            if (warnCombined.isNotEmpty()) {
                protectionWarningTv.visibility = View.VISIBLE
                protectionWarningTv.text = "⚠ $warnCombined"
            } else {
                protectionWarningTv.visibility = View.GONE
            }

            focusToggleBtn.text = if (s.isActive) "ON" else "OFF"
            focusToggleBtn.setTextColor(Color.WHITE)
            focusToggleBtn.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(50).toFloat()
                setColor(if (s.isActive) Color.parseColor("#059669") else accent)
            }

            // CPU & GPU Meters — STRICTLY REAL OR N/A
            cpuMeter.updateStyle(accent, secondary, settings.meterAnimationStyle, settings.sidebarAnimationIntensity)
            gpuMeter.updateStyle(accent, secondary, settings.meterAnimationStyle, settings.sidebarAnimationIntensity)

            val cpuSub = when {
                tel.cpuLoadActualPercent != null && tel.cpuAvgMhz != null -> "${tel.cpuAvgMhz}MHz"
                tel.cpuLoadActualPercent != null -> "LIVE"
                else -> "OS RESTRICTED"
            }
            cpuMeter.setTelemetry(tel.cpuLoadActualPercent, cpuSub)

            val gpuSub = when {
                tel.gpuLoadActualPercent != null && tel.gpuClockMhz != null -> "${tel.gpuClockMhz}MHz"
                tel.gpuLoadActualPercent != null -> "LIVE"
                else -> "UNSUPPORTED"
            }
            gpuMeter.setTelemetry(tel.gpuLoadActualPercent, gpuSub)

            // 6 Mini Stats
            statDuration.second.text = if (s.isActive) "%02d:%02d".format(Locale.US, mins, secs) else "Ready"
            statBattery.second.text = "${tel.batteryPercent}%${if (tel.isCharging) "⚡" else ""}"
            statTemp.second.text = if (tel.batteryTempC > 0f) "${tel.batteryTempC}°C" else "N/A"
            statRam.second.text = if (tel.availableRamMb > 0L) {
                String.format(Locale.US, "%.1f GB", tel.availableRamMb / 1024f)
            } else {
                "N/A"
            }
            statPing.second.text = when {
                tel.networkType == "Offline" -> "Offline"
                tel.lastPingMs != null -> "${tel.lastPingMs} ms"
                else -> "-- ms"
            }
            val currentProf = if (s.isActive) s.activePerformanceProfile else settings.performanceProfile
            statProfile.second.text = when {
                isBeast -> "BEAST ♥"
                currentProf == PerformanceProfile.BATTERY -> "SAVER"
                currentProf == PerformanceProfile.PERFORMANCE -> "BOOST"
                else -> "BALANCED"
            }

            // 3 Mode Buttons
            styleModeButton(btnBattery, "BATTERY SAVER", !isBeast && currentProf == PerformanceProfile.BATTERY, accent)
            styleModeButton(btnBalanced, "BALANCED", !isBeast && currentProf == PerformanceProfile.BALANCED, accent)
            styleModeButton(btnBeastBoost, "BEAST BOOST", isBeast || currentProf == PerformanceProfile.PERFORMANCE, accent)

            boostActionBtn.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(11).toFloat()
                setColor(accent)
            }

            // Update open drawer live content
            netStatsTvRef?.text = buildString {
                append("Type: ${tel.networkType} • Quality: ${tel.networkQualityLabel}\n")
                append("Ping: ${tel.lastPingMs?.let { "$it ms" } ?: "Tap Run Live Ping"}")
                tel.wifiSignalDbm?.let { append(" • Signal: $it dBm") }
                tel.wifiLinkSpeedMbps?.let { append(" (${it}Mbps)") }
            }
            pingGraphViewRef?.setData(tel.pingHistoryMs, accent)

            timerStatsTvRef?.text = buildString {
                append("Session Elapsed: %02d:%02d\n".format(Locale.US, mins, secs))
                val rem = s.gamingCountdownRemainingSec
                if (rem != null) {
                    append("Break Reminder: %02d:%02d remaining".format(Locale.US, rem / 60, rem % 60))
                } else {
                    append("Break Reminder: Off (select duration below)")
                }
            }

            batteryStatsTvRef?.text = buildString {
                append("Level: ${tel.batteryPercent}% • Temp: ${tel.batteryTempC}°C (${tel.thermalStatusLabel})\n")
                append("Voltage: ${tel.batteryVoltageMv}mV • Draw: ${tel.batteryCurrentMa?.let { "${it}mA" } ?: "N/A"}\n")
                append("Tip: ${recs.firstOrNull() ?: "Healthy"}")
            }

            val shortcutSig = "${isBeast}_${settings.sidebarNeonColor}_${settings.sidebarIconLayout}_" +
                "${settings.enabledSidebarShortcuts}_${settings.silenceCalls}_${settings.blockNotifications}_" +
                "${settings.brightnessLockEnabled}_${settings.telemetryHudEnabled}_${settings.fpsOverlayEnabled}_" +
                "${s.touchShieldActive}_${s.isScreenRecording}_${s.floatingMiniAppOpen}_${activeDrawer}_" +
                "${s.gamingCountdownRemainingSec}_${settings.customShortcutLabel}"

            if (shortcutSig != lastRenderedSignature) {
                lastRenderedSignature = shortcutSig
                renderShortcuts(accent)
            }
        }

        // Initial render + open entrance animation
        refreshAllUi()
        val panelWidth = minOf(dp(336), (screenWidth - dp(24)).coerceAtLeast(dp(260)))
        val cardLp = FrameLayout.LayoutParams(
            panelWidth,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            (if (side == SidebarSide.LEFT) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
        ).apply {
            val sideMargin = dp(12)
            if (side == SidebarSide.LEFT) marginStart = sideMargin else marginEnd = sideMargin
            topMargin = dp(20)
            bottomMargin = dp(20)
        }
        backdrop.addView(cardFrame, cardLp)

        if (settings.sidebarAnimationIntensity > 0.08f) {
            cardFrame.alpha = 0f
            cardFrame.translationX = (if (side == SidebarSide.LEFT) -dp(48) else dp(48)).toFloat()
            cardFrame.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(220L)
                .setInterpolator(OvershootInterpolator(0.8f))
                .start()
        }

        val liveJob = scope.launch {
            var tick = 0
            while (isActive) {
                refreshAllUi()
                if (continuousPingMonitoring && tick % 3 == 0) {
                    app.telemetryMonitor.runLatencyPing()
                }
                tick++
                delay(1000L)
            }
        }

        return backdrop to liveJob
    }
}
