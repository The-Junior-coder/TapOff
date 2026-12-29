package com.tapoff.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: TapOffPreferences

    private lateinit var bannerMessage: TextView
    private lateinit var tvAccessibilityStatus: TextView
    private lateinit var tvAccessibilityDetail: TextView
    private lateinit var btnEnableAccessibility: Button
    private lateinit var tvFloatingStatus: TextView
    private lateinit var btnToggleFloating: Button
    private lateinit var btnTestPowerMenu: Button

    private var tileSetupRequested = false
    private var powerMenuFailedFromTile = false

    private val stateListener = PowerAccessibilityService.StateListener { _, _, _ ->
        runOnUiThread {
            if (!isFinishing && !isDestroyed) {
                refreshUi()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = TapOffPreferences(this)

        bannerMessage = findViewById(R.id.bannerMessage)
        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus)
        tvAccessibilityDetail = findViewById(R.id.tvAccessibilityDetail)
        btnEnableAccessibility = findViewById(R.id.btnEnableAccessibility)
        tvFloatingStatus = findViewById(R.id.tvFloatingStatus)
        btnToggleFloating = findViewById(R.id.btnToggleFloating)
        btnTestPowerMenu = findViewById(R.id.btnTestPowerMenu)

        handleIntentExtras(intent)
        setupClickListeners()
        refreshUi()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
        refreshUi()
    }

    override fun onStart() {
        super.onStart()
        PowerAccessibilityService.addStateListener(stateListener)
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    override fun onStop() {
        PowerAccessibilityService.removeStateListener(stateListener)
        super.onStop()
    }

    private fun handleIntentExtras(intent: Intent?) {
        if (intent == null) return
        tileSetupRequested = intent.getBooleanExtra(EXTRA_TILE_SETUP_REQUIRED, false)
        powerMenuFailedFromTile = intent.getBooleanExtra(EXTRA_POWER_MENU_FAILED, false)
    }

    private fun setupClickListeners() {
        btnEnableAccessibility.setOnClickListener {
            if (!AccessibilityUtils.openAccessibilitySettings(this)) {
                Toast.makeText(
                    this,
                    R.string.error_accessibility_settings_unavailable,
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        btnToggleFloating.setOnClickListener {
            if (!isServiceActive()) {
                Toast.makeText(
                    this,
                    R.string.test_power_menu_disabled_msg,
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val nextVisible = !prefs.isFloatingButtonEnabled()
            prefs.setFloatingButtonEnabled(nextVisible)
            PowerAccessibilityService.setFloatingButtonVisible(nextVisible)
            refreshUi()
        }

        btnTestPowerMenu.setOnClickListener {
            if (!isServiceActive()) {
                Toast.makeText(
                    this,
                    R.string.test_power_menu_disabled_msg,
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            when (PowerAccessibilityService.triggerPowerMenu(this)) {
                PowerAccessibilityService.PowerMenuResult.SUCCESS -> {
                    powerMenuFailedFromTile = false
                    refreshUi()
                }
                PowerAccessibilityService.PowerMenuResult.SERVICE_DISABLED -> {
                    Toast.makeText(
                        this,
                        R.string.test_power_menu_disabled_msg,
                        Toast.LENGTH_SHORT
                    ).show()
                    refreshUi()
                }
                PowerAccessibilityService.PowerMenuResult.ACTION_FAILED -> {
                    Toast.makeText(
                        this,
                        R.string.power_menu_failed_msg,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun isServiceActive(): Boolean =
        AccessibilityUtils.isAccessibilityServiceEnabled(this) &&
            PowerAccessibilityService.isRunning

    private fun refreshUi() {
        val serviceEnabled = AccessibilityUtils.isAccessibilityServiceEnabled(this)
        val serviceRunning = PowerAccessibilityService.isRunning
        val fullyActive = serviceEnabled && serviceRunning

        when {
            fullyActive -> {
                tileSetupRequested = false
                tvAccessibilityStatus.text = getString(R.string.status_enabled)
                tvAccessibilityStatus.setBackgroundResource(R.drawable.bg_status_enabled)
                tvAccessibilityStatus.setTextColor(
                    ContextCompat.getColor(this, R.color.tapoff_status_enabled_text)
                )
                tvAccessibilityDetail.text = getString(R.string.status_enabled_detail)
                btnEnableAccessibility.text = getString(R.string.btn_open_accessibility_settings)
            }
            serviceEnabled -> {
                tvAccessibilityStatus.text = getString(R.string.status_restarting)
                tvAccessibilityStatus.setBackgroundResource(R.drawable.bg_status_disabled)
                tvAccessibilityStatus.setTextColor(
                    ContextCompat.getColor(this, R.color.tapoff_status_disabled_text)
                )
                tvAccessibilityDetail.text = getString(R.string.status_restarting_detail)
                btnEnableAccessibility.text = getString(R.string.btn_open_accessibility_settings)
            }
            else -> {
                tvAccessibilityStatus.text = getString(R.string.status_disabled)
                tvAccessibilityStatus.setBackgroundResource(R.drawable.bg_status_disabled)
                tvAccessibilityStatus.setTextColor(
                    ContextCompat.getColor(this, R.color.tapoff_status_disabled_text)
                )
                tvAccessibilityDetail.text = getString(R.string.status_disabled_detail)
                btnEnableAccessibility.text = getString(R.string.btn_enable_accessibility)
            }
        }

        val floatingEnabled = prefs.isFloatingButtonEnabled()
        btnToggleFloating.isEnabled = fullyActive
        btnToggleFloating.alpha = if (fullyActive) 1f else 0.45f
        btnTestPowerMenu.isEnabled = fullyActive
        btnTestPowerMenu.alpha = if (fullyActive) 1f else 0.45f

        if (!fullyActive) {
            tvFloatingStatus.text = getString(R.string.floating_status_requires_service)
            btnToggleFloating.text = getString(R.string.btn_show_floating)
        } else if (floatingEnabled) {
            tvFloatingStatus.text = getString(R.string.floating_status_visible)
            btnToggleFloating.text = getString(R.string.btn_hide_floating)
        } else {
            tvFloatingStatus.text = getString(R.string.floating_status_hidden)
            btnToggleFloating.text = getString(R.string.btn_show_floating)
        }

        val overlayError = PowerAccessibilityService.lastOverlayError
        when {
            overlayError != null && fullyActive && floatingEnabled -> {
                bannerMessage.visibility = View.VISIBLE
                bannerMessage.text = getString(R.string.error_overlay_failed, overlayError)
            }
            powerMenuFailedFromTile -> {
                bannerMessage.visibility = View.VISIBLE
                bannerMessage.text = getString(R.string.power_menu_failed_msg)
            }
            tileSetupRequested && !fullyActive -> {
                bannerMessage.visibility = View.VISIBLE
                bannerMessage.text = getString(R.string.tile_setup_banner)
            }
            else -> {
                bannerMessage.visibility = View.GONE
            }
        }
    }

    companion object {
        const val EXTRA_TILE_SETUP_REQUIRED = "extra_tile_setup_required"
        const val EXTRA_POWER_MENU_FAILED = "extra_power_menu_failed"
    }
}
