package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.example.HvnixoApplication
import com.example.system.FloatingLaunchOutcome
import com.example.system.FloatingWindowBoundsConfig
import com.example.system.InstalledAppItem
import com.example.system.NativeLaunchMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native Floating App Switcher Dock & Freeform Bounds Controller.
 *
 * Uses zero WebViews and zero fake app copies. Manages:
 * - Remembering & adjusting freeform launch bounds (x, y, width, height, opacity)
 * - Quick-switching between Favourite, Recent, and All Installed native Android apps
 * - Minimizing into a draggable floating bubble and restoring on tap
 * - Launching real installed apps in Freeform Window, Split-Screen, or Full-Screen
 * - Closing the floating dock or all floating overlays
 */
class FloatingMiniWindowController(
    private val context: Context,
    private val windowManager: WindowManager?,
    private val scope: CoroutineScope,
    private val onBoundsChanged: (FloatingWindowBoundsConfig) -> Unit
) {
    private var expandedWindowView: LinearLayout? = null
    private var minimizedBubbleView: FrameLayout? = null

    private var activeAppName: String = "Floating Apps"
    private var activePackageName: String = ""
    private var currentConfig = FloatingWindowBoundsConfig()

    val isOpen: Boolean
        get() = expandedWindowView != null || minimizedBubbleView != null

    @SuppressLint("ClickableViewAccessibility")
    fun openDock(
        focusAppName: String? = null,
        focusPackageName: String? = null,
        config: FloatingWindowBoundsConfig
    ) {
        if (!Settings.canDrawOverlays(context)) return
        val wm = windowManager ?: return
        val app = context.applicationContext as? HvnixoApplication ?: return

        if (!focusAppName.isNullOrBlank()) activeAppName = focusAppName
        if (!focusPackageName.isNullOrBlank()) activePackageName = focusPackageName
        currentConfig = config

        removeBubbleOnly()
        removeExpandedWindowOnly()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            alpha = config.opacity.coerceIn(0.35f, 1.0f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(18).toFloat()
                setColor(Color.parseColor("#FFFFFF"))
                setStroke(dpToPx(2), Color.parseColor("#1664FF"))
            }
            elevation = dpToPx(16).toFloat()
        }

        val windowLp = buildExpandedLayoutParams(config)

        // 1. Draggable Header Bar
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(10), dpToPx(6), dpToPx(6), dpToPx(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    dpToPx(16).toFloat(), dpToPx(16).toFloat(),
                    dpToPx(16).toFloat(), dpToPx(16).toFloat(),
                    0f, 0f, 0f, 0f
                )
                setColor(Color.parseColor("#EFF6FF"))
            }
        }

        val titleTv = TextView(context).apply {
            text = "⠿ ${activeAppName}"
            setTextColor(Color.parseColor("#0B1220"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val opacityStrip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dpToPx(10), dpToPx(4), dpToPx(10), dpToPx(4))
            setBackgroundColor(Color.parseColor("#F8FAFC"))
        }

        val alphaBtn = makeHeaderIconBtn("◐", "#1664FF") {
            opacityStrip.visibility = if (opacityStrip.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        val minimizeBtn = makeHeaderIconBtn("—", "#0F172A") {
            minimizeToBubble()
        }
        val closeAllBtn = makeHeaderIconBtn("✕", "#DC2626") {
            closeCompletely()
        }

        header.addView(titleTv)
        header.addView(alphaBtn)
        header.addView(minimizeBtn)
        header.addView(closeAllBtn)
        root.addView(header)

        // Transparency Strip
        val alphaLabel = TextView(context).apply {
            text = "Opacity ${(config.opacity * 100).roundToInt()}%"
            setTextColor(Color.parseColor("#334155"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        }
        val alphaSeek = SeekBar(context).apply {
            max = 65
            progress = ((config.opacity * 100).roundToInt() - 35).coerceIn(0, 65)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val alphaPct = (p + 35).coerceIn(35, 100)
                    val newAlpha = alphaPct / 100f
                    alphaLabel.text = "Opacity $alphaPct%"
                    root.alpha = newAlpha
                    currentConfig = currentConfig.copy(opacity = newAlpha)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    onBoundsChanged(currentConfig)
                }
            })
        }
        opacityStrip.addView(alphaLabel)
        opacityStrip.addView(alphaSeek, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(opacityStrip)

        // Dragging on header moves dock and updates remembered freeform window X/Y
        val metrics = context.resources.displayMetrics
        var dragDownX = 0f
        var dragDownY = 0f
        var startX = windowLp.x
        var startY = windowLp.y

        header.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    dragDownX = event.rawX
                    dragDownY = event.rawY
                    startX = windowLp.x
                    startY = windowLp.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - dragDownX).roundToInt()
                    val dy = (event.rawY - dragDownY).roundToInt()
                    windowLp.x = (startX + dx).coerceIn(0, (metrics.widthPixels - dpToPx(80)).coerceAtLeast(0))
                    windowLp.y = (startY + dy).coerceIn(dpToPx(16), (metrics.heightPixels - dpToPx(80)).coerceAtLeast(dpToPx(16)))
                    runCatching { wm.updateViewLayout(root, windowLp) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val density = metrics.density.coerceAtLeast(1f)
                    currentConfig = currentConfig.copy(
                        xDp = (windowLp.x / density).roundToInt(),
                        yDp = (windowLp.y / density).roundToInt()
                    )
                    onBoundsChanged(currentConfig)
                    true
                }
                else -> false
            }
        }

        // 2. Native Switcher Content + Resize Handle
        val bodyContainer = FrameLayout(context)
        val contentCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(10), dpToPx(8), dpToPx(10), dpToPx(10))
        }

        val boundsTv = TextView(context).apply {
            text = "Window Frame: ${currentConfig.widthDp}×${currentConfig.heightDp}dp @ (${currentConfig.xDp}, ${currentConfig.yDp})"
            setTextColor(Color.parseColor("#1664FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        }
        val statusTv = TextView(context).apply {
            text = "Select any installed app to launch natively in Floating, Split-Screen, or Full-Screen."
            setTextColor(Color.parseColor("#475569"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dpToPx(3), 0, dpToPx(6))
        }
        contentCol.addView(boundsTv)
        contentCol.addView(statusTv)

        // Active / Focused App Action Row (if an app is selected)
        val activeBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dpToPx(6))
            visibility = if (activePackageName.isNotBlank()) View.VISIBLE else View.GONE
        }
        val btnFloatActive = makeSmallPillBtn("Float", true) {
            if (activePackageName.isNotBlank()) {
                launchNativeAndRecord(app, activePackageName, activeAppName, NativeLaunchMode.AUTO_FLOATING, statusTv)
            }
        }
        val btnSplitActive = makeSmallPillBtn("Split", false) {
            if (activePackageName.isNotBlank()) {
                launchNativeAndRecord(app, activePackageName, activeAppName, NativeLaunchMode.SPLIT_SCREEN, statusTv)
            }
        }
        val btnFullActive = makeSmallPillBtn("Full Screen", false) {
            if (activePackageName.isNotBlank()) {
                launchNativeAndRecord(app, activePackageName, activeAppName, NativeLaunchMode.FULL_SCREEN, statusTv)
            }
        }
        activeBar.addView(btnFloatActive, LinearLayout.LayoutParams(0, dpToPx(32), 1f).apply { marginEnd = dpToPx(4) })
        activeBar.addView(btnSplitActive, LinearLayout.LayoutParams(0, dpToPx(32), 1f).apply { marginEnd = dpToPx(4) })
        activeBar.addView(btnFullActive, LinearLayout.LayoutParams(0, dpToPx(32), 1f))
        contentCol.addView(activeBar)

        // Search Box
        val searchBox = EditText(context).apply {
            hint = "Search installed apps..."
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#0B1220"))
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(dpToPx(10), dpToPx(6), dpToPx(10), dpToPx(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(10).toFloat()
                setColor(Color.parseColor("#F1F5F9"))
            }
        }
        contentCol.addView(
            searchBox,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dpToPx(6)
            }
        )

        // Filter Tabs: Favs | Recent | All
        val tabRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dpToPx(6))
        }
        var currentTab = 0 // 0=Favourites, 1=Recent, 2=All
        val tabFav = makeSmallPillBtn("Favourites", true) {}
        val tabRecent = makeSmallPillBtn("Recent", false) {}
        val tabAll = makeSmallPillBtn("All Apps", false) {}
        tabRow.addView(tabFav, LinearLayout.LayoutParams(0, dpToPx(30), 1f).apply { marginEnd = dpToPx(4) })
        tabRow.addView(tabRecent, LinearLayout.LayoutParams(0, dpToPx(30), 1f).apply { marginEnd = dpToPx(4) })
        tabRow.addView(tabAll, LinearLayout.LayoutParams(0, dpToPx(30), 1f))
        contentCol.addView(tabRow)

        val scroll = ScrollView(context)
        val listCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listCol)
        contentCol.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        val closeAllBottomBtn = Button(context).apply {
            text = "Close All Floating Windows"
            isAllCaps = false
            setTextColor(Color.parseColor("#DC2626"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(10).toFloat()
                setColor(Color.parseColor("#FEF2F2"))
            }
            setOnClickListener { closeCompletely() }
        }
        contentCol.addView(
            closeAllBottomBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dpToPx(34)).apply {
                topMargin = dpToPx(6)
            }
        )

        var allInstalled: List<InstalledAppItem> = emptyList()
        var favouriteSet: Set<String> = emptySet()
        var recentList: List<String> = emptyList()

        fun renderAppList() {
            listCol.removeAllViews()
            val q = searchBox.text?.toString().orEmpty().trim()
            val source = when {
                q.isNotEmpty() -> allInstalled.filter {
                    it.displayName.contains(q, ignoreCase = true) ||
                        it.packageName.contains(q, ignoreCase = true)
                }
                currentTab == 0 -> {
                    val favs = allInstalled.filter { favouriteSet.contains(it.packageName) }
                    if (favs.isNotEmpty()) favs else allInstalled.take(12)
                }
                currentTab == 1 -> {
                    val byPkg = allInstalled.associateBy { it.packageName }
                    recentList.mapNotNull { byPkg[it] }
                }
                else -> allInstalled
            }

            if (source.isEmpty()) {
                val empty = TextView(context).apply {
                    text = if (currentTab == 1) "No recently launched floating apps yet." else "No installed apps match your search."
                    setTextColor(Color.parseColor("#64748B"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setPadding(dpToPx(4), dpToPx(8), dpToPx(4), dpToPx(8))
                }
                listCol.addView(empty)
                return
            }

            source.take(40).forEach { item ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dpToPx(6), dpToPx(5), dpToPx(6), dpToPx(5))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dpToPx(10).toFloat()
                        setColor(Color.parseColor("#F8FAFC"))
                    }
                }
                val iconView = ImageView(context).apply {
                    setImageDrawable(app.gameDetector.loadAppIconDrawable(item.packageName))
                }
                val nameTv = TextView(context).apply {
                    text = item.displayName
                    setTextColor(Color.parseColor("#0B1220"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dpToPx(8)
                        marginEnd = dpToPx(6)
                    }
                }
                val openBtn = makeSmallPillBtn("Float", true) {
                    activeAppName = item.displayName
                    activePackageName = item.packageName
                    titleTv.text = "⠿ ${item.displayName}"
                    activeBar.visibility = View.VISIBLE
                    launchNativeAndRecord(app, item.packageName, item.displayName, NativeLaunchMode.AUTO_FLOATING, statusTv)
                }
                val splitBtn = makeSmallPillBtn("⧉", false) {
                    activeAppName = item.displayName
                    activePackageName = item.packageName
                    titleTv.text = "⠿ ${item.displayName}"
                    activeBar.visibility = View.VISIBLE
                    launchNativeAndRecord(app, item.packageName, item.displayName, NativeLaunchMode.SPLIT_SCREEN, statusTv)
                }

                row.addView(iconView, LinearLayout.LayoutParams(dpToPx(28), dpToPx(28)))
                row.addView(nameTv)
                row.addView(splitBtn, LinearLayout.LayoutParams(dpToPx(34), dpToPx(30)).apply { marginEnd = dpToPx(4) })
                row.addView(openBtn, LinearLayout.LayoutParams(dpToPx(58), dpToPx(30)))

                listCol.addView(
                    row,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dpToPx(5)
                    }
                )
            }
        }

        fun selectTab(idx: Int) {
            currentTab = idx
            stylePillBtn(tabFav, idx == 0)
            stylePillBtn(tabRecent, idx == 1)
            stylePillBtn(tabAll, idx == 2)
            renderAppList()
        }
        tabFav.setOnClickListener { selectTab(0) }
        tabRecent.setOnClickListener { selectTab(1) }
        tabAll.setOnClickListener { selectTab(2) }

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderAppList()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        scope.launch(Dispatchers.IO) {
            val scanned = app.gameDetector.scanLaunchableApps()
            val s = app.repository.getSettingsOnce()
            allInstalled = scanned
            favouriteSet = s.floatingAppsPackages
            recentList = s.recentFloatingPackages
            launch(Dispatchers.Main) { renderAppList() }
        }

        bodyContainer.addView(
            contentCol,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // Bottom-right resize handle for remembered window bounds
        val resizeHandle = TextView(context).apply {
            text = "↘"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC1664FF"))
            }
        }
        val resizeLp = FrameLayout.LayoutParams(dpToPx(26), dpToPx(26), Gravity.BOTTOM or Gravity.END).apply {
            marginEnd = dpToPx(4)
            bottomMargin = dpToPx(4)
        }
        var resizeDownX = 0f
        var resizeDownY = 0f
        var startW = windowLp.width
        var startH = windowLp.height
        resizeHandle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    resizeDownX = event.rawX
                    resizeDownY = event.rawY
                    startW = windowLp.width
                    startH = windowLp.height
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dw = (event.rawX - resizeDownX).roundToInt()
                    val dh = (event.rawY - resizeDownY).roundToInt()
                    windowLp.width = (startW + dw).coerceIn(dpToPx(240), (metrics.widthPixels - dpToPx(16)).coerceAtLeast(dpToPx(240)))
                    windowLp.height = (startH + dh).coerceIn(dpToPx(260), (metrics.heightPixels - dpToPx(48)).coerceAtLeast(dpToPx(260)))
                    runCatching { wm.updateViewLayout(root, windowLp) }
                    val density = metrics.density.coerceAtLeast(1f)
                    val wDp = (windowLp.width / density).roundToInt()
                    val hDp = (windowLp.height / density).roundToInt()
                    boundsTv.text = "Window Frame: ${wDp}×${hDp}dp @ (${currentConfig.xDp}, ${currentConfig.yDp})"
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val density = metrics.density.coerceAtLeast(1f)
                    currentConfig = currentConfig.copy(
                        widthDp = (windowLp.width / density).roundToInt(),
                        heightDp = (windowLp.height / density).roundToInt()
                    )
                    onBoundsChanged(currentConfig)
                    true
                }
                else -> false
            }
        }
        bodyContainer.addView(resizeHandle, resizeLp)

        root.addView(
            bodyContainer,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        runCatching {
            wm.addView(root, windowLp)
            expandedWindowView = root
            GamingSessionStateHolder.update {
                it.copy(
                    floatingMiniAppOpen = true,
                    floatingMiniAppMinimized = false,
                    floatingMiniAppName = activeAppName
                )
            }
        }
    }

    private fun launchNativeAndRecord(
        app: HvnixoApplication,
        packageName: String,
        displayName: String,
        mode: NativeLaunchMode,
        statusTv: TextView
    ) {
        val outcome = app.floatingAppsManager.launchApp(
            packageName = packageName,
            displayName = displayName,
            boundsConfig = currentConfig,
            mode = mode
        )
        when (outcome) {
            is FloatingLaunchOutcome.LaunchedFreeform -> {
                statusTv.text = outcome.note
                recordRecentNativeLaunch(app, packageName)
            }
            is FloatingLaunchOutcome.LaunchedSplitScreen -> {
                statusTv.text = outcome.note
                recordRecentNativeLaunch(app, packageName)
            }
            is FloatingLaunchOutcome.LaunchedFullScreen -> {
                statusTv.text = outcome.note
                recordRecentNativeLaunch(app, packageName)
                minimizeToBubble()
            }
            is FloatingLaunchOutcome.NotInstalled -> {
                statusTv.text = outcome.reason
            }
            is FloatingLaunchOutcome.UnsupportedFallback -> {
                statusTv.text = outcome.reason
            }
        }
    }

    private fun recordRecentNativeLaunch(app: HvnixoApplication, packageName: String) {
        scope.launch(Dispatchers.IO) {
            app.repository.updateSettings { s ->
                val updatedRecent = (listOf(packageName) + s.recentFloatingPackages.filterNot { it == packageName }).take(12)
                s.copy(recentFloatingPackages = updatedRecent)
            }
        }
        GamingSessionStateHolder.update { state ->
            val updatedActive = (listOf(packageName) + state.activeFloatingPackages.filterNot { it == packageName }).take(8)
            state.copy(activeFloatingPackages = updatedActive)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun minimizeToBubble() {
        val wm = windowManager ?: return
        val app = context.applicationContext as? HvnixoApplication
        removeExpandedWindowOnly()
        removeBubbleOnly()

        val bubbleSize = dpToPx(54)
        val bubble = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1664FF"))
                setStroke(dpToPx(2), Color.WHITE)
            }
            elevation = dpToPx(10).toFloat()
        }

        val iconDrawable = if (activePackageName.isNotBlank()) {
            app?.gameDetector?.loadAppIconDrawable(activePackageName)
        } else {
            null
        }
        if (iconDrawable != null) {
            val iconIv = ImageView(context).apply {
                setImageDrawable(iconDrawable)
                setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8))
            }
            bubble.addView(
                iconIv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        } else {
            val initialTv = TextView(context).apply {
                text = activeAppName.take(2).uppercase()
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTypeface(typeface, Typeface.BOLD)
                gravity = Gravity.CENTER
            }
            bubble.addView(
                initialTv,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        val metrics = context.resources.displayMetrics
        val lp = WindowManager.LayoutParams(
            bubbleSize,
            bubbleSize,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dpToPx(currentConfig.xDp).coerceIn(0, (metrics.widthPixels - bubbleSize).coerceAtLeast(0))
            y = dpToPx(currentConfig.yDp).coerceIn(dpToPx(32), (metrics.heightPixels - bubbleSize - dpToPx(32)).coerceAtLeast(dpToPx(32)))
        }

        var downX = 0f
        var downY = 0f
        var startX = lp.x
        var startY = lp.y
        var moved = false

        bubble.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > dpToPx(6) || abs(dy) > dpToPx(6)) moved = true
                    if (moved) {
                        lp.x = (startX + dx.roundToInt()).coerceIn(0, (metrics.widthPixels - bubbleSize).coerceAtLeast(0))
                        lp.y = (startY + dy.roundToInt()).coerceIn(dpToPx(24), (metrics.heightPixels - bubbleSize - dpToPx(24)).coerceAtLeast(dpToPx(24)))
                        runCatching { wm.updateViewLayout(bubble, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        openDock(activeAppName, activePackageName, currentConfig)
                    } else {
                        val density = metrics.density.coerceAtLeast(1f)
                        currentConfig = currentConfig.copy(
                            xDp = (lp.x / density).roundToInt(),
                            yDp = (lp.y / density).roundToInt()
                        )
                        onBoundsChanged(currentConfig)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(bubble, lp)
            minimizedBubbleView = bubble
            GamingSessionStateHolder.update {
                it.copy(
                    floatingMiniAppOpen = true,
                    floatingMiniAppMinimized = true,
                    floatingMiniAppName = activeAppName
                )
            }
        }
    }

    fun closeCompletely() {
        removeExpandedWindowOnly()
        removeBubbleOnly()
        GamingSessionStateHolder.update {
            it.copy(
                floatingMiniAppOpen = false,
                floatingMiniAppMinimized = false,
                floatingMiniAppName = null,
                activeFloatingPackages = emptyList()
            )
        }
    }

    private fun removeExpandedWindowOnly() {
        expandedWindowView?.let { runCatching { windowManager?.removeView(it) } }
        expandedWindowView = null
    }

    private fun removeBubbleOnly() {
        minimizedBubbleView?.let { runCatching { windowManager?.removeView(it) } }
        minimizedBubbleView = null
    }

    private fun buildExpandedLayoutParams(config: FloatingWindowBoundsConfig): WindowManager.LayoutParams {
        val metrics = context.resources.displayMetrics
        val wPx = dpToPx(config.widthDp).coerceIn(dpToPx(240), (metrics.widthPixels - dpToPx(16)).coerceAtLeast(dpToPx(240)))
        val hPx = dpToPx(config.heightDp).coerceIn(dpToPx(260), (metrics.heightPixels - dpToPx(48)).coerceAtLeast(dpToPx(260)))
        return WindowManager.LayoutParams(
            wPx,
            hPx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dpToPx(config.xDp).coerceIn(0, (metrics.widthPixels - wPx).coerceAtLeast(0))
            y = dpToPx(config.yDp).coerceIn(dpToPx(24), (metrics.heightPixels - hPx - dpToPx(24)).coerceAtLeast(dpToPx(24)))
        }
    }

    private fun makeHeaderIconBtn(label: String, colorHex: String, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor(colorHex))
            setBackgroundColor(Color.TRANSPARENT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            minWidth = dpToPx(30)
            minimumWidth = dpToPx(30)
            minHeight = dpToPx(30)
            minimumHeight = dpToPx(30)
            setPadding(dpToPx(4), dpToPx(2), dpToPx(4), dpToPx(2))
            setOnClickListener { onClick() }
        }
    }

    private fun makeSmallPillBtn(label: String, active: Boolean, onClick: () -> Unit): Button {
        return Button(context).apply {
            text = label
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            minHeight = 0
            minimumHeight = 0
            minWidth = 0
            minimumWidth = 0
            setPadding(dpToPx(6), dpToPx(3), dpToPx(6), dpToPx(3))
            stylePillBtn(this, active)
            setOnClickListener { onClick() }
        }
    }

    private fun stylePillBtn(btn: Button, active: Boolean) {
        btn.setTextColor(if (active) Color.WHITE else Color.parseColor("#0B1220"))
        btn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(8).toFloat()
            setColor(if (active) Color.parseColor("#1664FF") else Color.parseColor("#EEF3FB"))
        }
    }

    private fun dpToPx(dp: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()
}
