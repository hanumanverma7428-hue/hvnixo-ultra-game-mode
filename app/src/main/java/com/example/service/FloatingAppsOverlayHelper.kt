package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.HvnixoApplication
import com.example.data.db.SidebarSide
import com.example.data.prefs.GlobalSettingsState
import com.example.system.FloatingLaunchOutcome
import com.example.system.FloatingWindowBoundsConfig
import com.example.system.InstalledAppItem
import com.example.system.NativeLaunchMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

object FloatingAppsOverlayHelper {

    fun buildLauncherCard(
        context: Context,
        app: HvnixoApplication,
        scope: CoroutineScope,
        settings: GlobalSettingsState,
        dockController: FloatingMiniWindowController,
        onBackToAssistant: () -> Unit,
        onDismissOverlay: () -> Unit
    ): LinearLayout {
        val side = settings.sidebarSide
        val caps = app.floatingAppsManager.inspectCapabilities()

        fun dp(dpVal: Int): Int = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dpVal.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()

        fun styleChip(btn: Button, label: String, active: Boolean) {
            btn.text = label
            btn.isAllCaps = false
            btn.minHeight = 0
            btn.minimumHeight = 0
            btn.minWidth = 0
            btn.minimumWidth = 0
            btn.setPadding(dp(7), dp(4), dp(7), dp(4))
            btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            btn.setTextColor(if (active) Color.WHITE else Color.parseColor("#0B1220"))
            btn.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(9).toFloat()
                setColor(if (active) Color.parseColor("#1664FF") else Color.parseColor("#EEF3FB"))
            }
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(22).toFloat()
                setColor(Color.WHITE)
                setStroke(dp(1), Color.parseColor("#D0E0FF"))
            }
            elevation = dp(14).toFloat()
        }

        var cardDownX = 0f
        card.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    cardDownX = ev.rawX
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - cardDownX
                    val outwardDx = if (side == SidebarSide.LEFT) -dx else dx
                    if (outwardDx > dp(54)) {
                        onDismissOverlay()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        // Header
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val backBtn = Button(context).apply {
            text = "←"
            setTextColor(Color.parseColor("#1664FF"))
            setBackgroundColor(Color.TRANSPARENT)
            minWidth = dp(34)
            minimumWidth = dp(34)
            setOnClickListener { onBackToAssistant() }
        }
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleTv = TextView(context).apply {
            text = "⧉ Floating Native Apps"
            setTextColor(Color.parseColor("#0B1220"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(typeface, Typeface.BOLD)
        }
        val subtitleTv = TextView(context).apply {
            text = caps.freeformSourceLabel
            setTextColor(Color.parseColor("#1664FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
        }
        titleCol.addView(titleTv)
        titleCol.addView(subtitleTv)

        val closeBtn = Button(context).apply {
            text = "✕"
            setTextColor(Color.parseColor("#475569"))
            setBackgroundColor(Color.TRANSPARENT)
            minWidth = dp(34)
            minimumWidth = dp(34)
            setOnClickListener { onDismissOverlay() }
        }
        header.addView(backBtn)
        header.addView(titleCol)
        header.addView(closeBtn)
        card.addView(header)

        val statusTv = TextView(context).apply {
            text = "Launches real installed apps directly — logins & sessions stay intact."
            setTextColor(Color.parseColor("#475569"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(4), 0, dp(6))
        }
        card.addView(statusTv)

        // Launch Mode Toggle: Floating Window vs Split-Screen
        var preferSplit = settings.floatingPreferSplitScreen
        val modeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(6))
        }
        val modeBtn = Button(context).apply {
            styleChip(
                this,
                if (preferSplit) "Mode: Split-Screen" else "Mode: Floating Window",
                true
            )
        }
        modeBtn.setOnClickListener {
            preferSplit = !preferSplit
            styleChip(
                modeBtn,
                if (preferSplit) "Mode: Split-Screen" else "Mode: Floating Window",
                true
            )
            scope.launch(Dispatchers.IO) {
                app.repository.updateSettings { it.copy(floatingPreferSplitScreen = preferSplit) }
            }
        }
        val dockBtn = Button(context).apply {
            styleChip(this, "Floating Dock", false)
            setOnClickListener {
                onDismissOverlay()
                val bounds = FloatingWindowBoundsConfig(
                    xDp = settings.floatingWindowX,
                    yDp = settings.floatingWindowY,
                    widthDp = settings.floatingWindowWidthDp,
                    heightDp = settings.floatingWindowHeightDp,
                    opacity = settings.floatingWindowOpacity,
                    preferSplitScreen = preferSplit
                )
                dockController.openDock(config = bounds)
            }
        }
        modeRow.addView(modeBtn, LinearLayout.LayoutParams(0, dp(32), 1.3f).apply { marginEnd = dp(4) })
        modeRow.addView(dockBtn, LinearLayout.LayoutParams(0, dp(32), 1f))
        card.addView(modeRow)

        // Search Bar
        val searchEdit = EditText(context).apply {
            hint = "Search all installed apps (Instagram, WhatsApp...)"
            setSingleLine(true)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(Color.parseColor("#0B1220"))
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#F1F5F9"))
            }
        }
        card.addView(
            searchEdit,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
        )

        // Filter Tabs: All Apps | Favourites | Recent
        val tabsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(6))
        }
        var activeTab = 0 // 0=Favourites, 1=Recent, 2=All
        val tabFav = Button(context)
        val tabRecent = Button(context)
        val tabAll = Button(context)
        styleChip(tabFav, "★ Favourites", true)
        styleChip(tabRecent, "⏱ Recent", false)
        styleChip(tabAll, "All Apps", false)
        tabsRow.addView(tabFav, LinearLayout.LayoutParams(0, dp(30), 1f).apply { marginEnd = dp(4) })
        tabsRow.addView(tabRecent, LinearLayout.LayoutParams(0, dp(30), 1f).apply { marginEnd = dp(4) })
        tabsRow.addView(tabAll, LinearLayout.LayoutParams(0, dp(30), 1f))
        card.addView(tabsRow)

        // Fallback Bar shown only when OS restricts Freeform
        val fallbackBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(0, dp(2), 0, dp(6))
        }
        card.addView(fallbackBar)

        val scroll = ScrollView(context)
        val listCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listCol)
        card.addView(
            scroll,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(235))
        )

        val closeAllBtn = Button(context).apply {
            styleChip(this, "✕ Close All Floating Windows", false)
            setTextColor(Color.parseColor("#DC2626"))
            setOnClickListener {
                dockController.closeCompletely()
                onDismissOverlay()
            }
        }
        card.addView(
            closeAllBtn,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(34)).apply {
                topMargin = dp(6)
            }
        )

        var allInstalled: List<InstalledAppItem> = emptyList()
        var favSet: MutableSet<String> = settings.floatingAppsPackages.toMutableSet()
        var recentList: MutableList<String> = settings.recentFloatingPackages.toMutableList()

        fun recordRecent(pkg: String) {
            recentList.remove(pkg)
            recentList.add(0, pkg)
            if (recentList.size > 12) recentList = recentList.take(12).toMutableList()
            scope.launch(Dispatchers.IO) {
                app.repository.updateSettings { s ->
                    val nextRecent = (listOf(pkg) + s.recentFloatingPackages.filterNot { it == pkg }).take(12)
                    s.copy(recentFloatingPackages = nextRecent)
                }
            }
            GamingSessionStateHolder.update { st ->
                st.copy(activeFloatingPackages = (listOf(pkg) + st.activeFloatingPackages.filterNot { it == pkg }).take(8))
            }
        }

        fun launchSelectedApp(pkg: String, displayName: String, modeOverride: NativeLaunchMode? = null) {
            val bounds = FloatingWindowBoundsConfig(
                xDp = settings.floatingWindowX,
                yDp = settings.floatingWindowY,
                widthDp = settings.floatingWindowWidthDp,
                heightDp = settings.floatingWindowHeightDp,
                opacity = settings.floatingWindowOpacity,
                preferSplitScreen = preferSplit
            )
            val chosenMode = modeOverride ?: if (preferSplit) NativeLaunchMode.SPLIT_SCREEN else NativeLaunchMode.AUTO_FLOATING
            when (val outcome = app.floatingAppsManager.launchApp(pkg, displayName, bounds, chosenMode)) {
                is FloatingLaunchOutcome.LaunchedFreeform -> {
                    recordRecent(pkg)
                    onDismissOverlay()
                    dockController.openDock(displayName, pkg, bounds)
                }
                is FloatingLaunchOutcome.LaunchedSplitScreen -> {
                    recordRecent(pkg)
                    onDismissOverlay()
                }
                is FloatingLaunchOutcome.LaunchedFullScreen -> {
                    recordRecent(pkg)
                    onDismissOverlay()
                }
                is FloatingLaunchOutcome.NotInstalled -> {
                    statusTv.text = outcome.reason
                    fallbackBar.visibility = View.GONE
                }
                is FloatingLaunchOutcome.UnsupportedFallback -> {
                    statusTv.text = outcome.reason
                    fallbackBar.removeAllViews()
                    fallbackBar.visibility = View.VISIBLE
                    if (outcome.canTrySplitScreen) {
                        val trySplit = Button(context).apply {
                            styleChip(this, "Split-Screen", true)
                            setOnClickListener {
                                val res = app.floatingAppsManager.launchInSplitScreen(pkg, displayName)
                                if (res is FloatingLaunchOutcome.LaunchedSplitScreen) {
                                    recordRecent(pkg)
                                    onDismissOverlay()
                                } else if (res is FloatingLaunchOutcome.UnsupportedFallback) {
                                    statusTv.text = res.reason
                                }
                            }
                        }
                        fallbackBar.addView(
                            trySplit,
                            LinearLayout.LayoutParams(0, dp(32), 1f).apply { marginEnd = dp(4) }
                        )
                    }
                    if (outcome.canLaunchFullScreen) {
                        val tryFull = Button(context).apply {
                            styleChip(this, "Open Full Screen", false)
                            setOnClickListener {
                                val res = app.floatingAppsManager.launchFullScreen(pkg, displayName)
                                if (res is FloatingLaunchOutcome.LaunchedFullScreen) {
                                    recordRecent(pkg)
                                    onDismissOverlay()
                                }
                            }
                        }
                        fallbackBar.addView(tryFull, LinearLayout.LayoutParams(0, dp(32), 1f))
                    }
                }
            }
        }

        fun renderList() {
            listCol.removeAllViews()
            val q = searchEdit.text?.toString().orEmpty().trim()
            val itemsToShow = when {
                q.isNotEmpty() -> allInstalled.filter {
                    it.displayName.contains(q, ignoreCase = true) ||
                        it.packageName.contains(q, ignoreCase = true)
                }
                activeTab == 0 -> allInstalled.filter { favSet.contains(it.packageName) }
                activeTab == 1 -> {
                    val map = allInstalled.associateBy { it.packageName }
                    recentList.mapNotNull { map[it] }
                }
                else -> allInstalled
            }

            if (itemsToShow.isEmpty()) {
                val emptyMsg = when {
                    q.isNotEmpty() -> "No installed app matches \"$q\"."
                    activeTab == 0 -> "No favourite apps yet. Switch to All Apps and tap ★ to pin favourites."
                    activeTab == 1 -> "No recently opened floating apps yet."
                    else -> "No launchable apps detected on this device."
                }
                val emptyTv = TextView(context).apply {
                    text = emptyMsg
                    setTextColor(Color.parseColor("#64748B"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    setPadding(dp(4), dp(10), dp(4), dp(10))
                }
                listCol.addView(emptyTv)
                return
            }

            itemsToShow.take(60).forEach { item ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(6), dp(5), dp(6), dp(5))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.parseColor("#F8FAFC"))
                    }
                }

                val iconView = ImageView(context).apply {
                    setImageDrawable(app.gameDetector.loadAppIconDrawable(item.packageName))
                }
                val nameCol = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginStart = dp(8)
                        marginEnd = dp(6)
                    }
                }
                val nameTv = TextView(context).apply {
                    text = item.displayName
                    setTextColor(Color.parseColor("#0B1220"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    setTypeface(typeface, Typeface.BOLD)
                    maxLines = 1
                }
                val catTv = TextView(context).apply {
                    text = item.categoryLabel
                    setTextColor(Color.parseColor("#64748B"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    maxLines = 1
                }
                nameCol.addView(nameTv)
                nameCol.addView(catTv)

                val isFav = favSet.contains(item.packageName)
                val favBtn = Button(context).apply {
                    styleChip(this, if (isFav) "★" else "☆", isFav)
                }
                favBtn.setOnClickListener {
                    if (favSet.contains(item.packageName)) {
                        favSet.remove(item.packageName)
                    } else {
                        favSet.add(item.packageName)
                    }
                    val nowFav = favSet.contains(item.packageName)
                    styleChip(favBtn, if (nowFav) "★" else "☆", nowFav)
                    scope.launch(Dispatchers.IO) {
                        val snapshotFavs = favSet.toSet()
                        app.repository.updateSettings {
                            it.copy(floatingAppsInitialized = true, floatingAppsPackages = snapshotFavs)
                        }
                    }
                    if (activeTab == 0 && !nowFav) renderList()
                }

                val launchBtn = Button(context).apply {
                    styleChip(this, if (preferSplit) "Split" else "Float", true)
                    setOnClickListener { launchSelectedApp(item.packageName, item.displayName) }
                }

                row.addView(iconView, LinearLayout.LayoutParams(dp(30), dp(30)))
                row.addView(nameCol)
                row.addView(favBtn, LinearLayout.LayoutParams(dp(32), dp(30)).apply { marginEnd = dp(4) })
                row.addView(launchBtn, LinearLayout.LayoutParams(dp(58), dp(30)))

                listCol.addView(
                    row,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = dp(5)
                    }
                )
            }
        }

        fun selectTab(idx: Int) {
            activeTab = idx
            styleChip(tabFav, "★ Favourites", idx == 0)
            styleChip(tabRecent, "⏱ Recent", idx == 1)
            styleChip(tabAll, "All Apps", idx == 2)
            renderList()
        }
        tabFav.setOnClickListener { selectTab(0) }
        tabRecent.setOnClickListener { selectTab(1) }
        tabAll.setOnClickListener { selectTab(2) }

        searchEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderList()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        val loadingTv = TextView(context).apply {
            text = "Scanning all installed apps via PackageManager..."
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            setPadding(0, dp(6), 0, dp(6))
        }
        listCol.addView(loadingTv)

        scope.launch(Dispatchers.IO) {
            val installed = app.gameDetector.scanLaunchableApps()
            val latestSettings = app.repository.getSettingsOnce()
            allInstalled = installed
            favSet = if (latestSettings.floatingAppsInitialized) {
                latestSettings.floatingAppsPackages.toMutableSet()
            } else {
                val defaults = app.floatingAppsManager.pickDefaultFloatingPackages(installed)
                app.repository.updateSettings {
                    it.copy(floatingAppsInitialized = true, floatingAppsPackages = defaults)
                }
                defaults.toMutableSet()
            }
            recentList = latestSettings.recentFloatingPackages.toMutableList()
            launch(Dispatchers.Main) {
                renderList()
            }
        }

        return card
    }
}
