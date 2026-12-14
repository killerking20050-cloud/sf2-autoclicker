package com.sf2.autoclicker

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var tvOverlayStatus: TextView
    private lateinit var tvAccessibilityStatus: TextView

    private lateinit var etStartX: EditText
    private lateinit var etStartY: EditText
    private lateinit var etFinishX: EditText
    private lateinit var etFinishY: EditText
    private lateinit var cbEnableAttack: CheckBox
    private lateinit var etAttackX: EditText
    private lateinit var etAttackY: EditText
    private lateinit var etCycleDelay: EditText
    private lateinit var etRandomJitter: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = PrefsManager(this)

        tvOverlayStatus = findViewById(R.id.tvOverlayStatus)
        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus)
        etStartX = findViewById(R.id.etStartX)
        etStartY = findViewById(R.id.etStartY)
        etFinishX = findViewById(R.id.etFinishX)
        etFinishY = findViewById(R.id.etFinishY)
        cbEnableAttack = findViewById(R.id.cbEnableAttack)
        etAttackX = findViewById(R.id.etAttackX)
        etAttackY = findViewById(R.id.etAttackY)
        etCycleDelay = findViewById(R.id.etCycleDelay)
        etRandomJitter = findViewById(R.id.etRandomJitter)

        findViewById<Button>(R.id.btnGrantOverlay).setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        findViewById<Button>(R.id.btnGrantAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnSaveSettings).setOnClickListener {
            saveFields()
            Toast.makeText(this, "Настройки сохранены", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnToggleOverlay).setOnClickListener {
            saveFields()
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Сначала разрешите показ поверх окон", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (AutoClickAccessibilityService.instance == null) {
                Toast.makeText(this, "Сначала включите Accessibility Service", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val intent = Intent(this, OverlayService::class.java)
            if (OverlayService.isRunningService) {
                stopService(intent)
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadFields()
        updatePermissionStatus()
    }

    private fun loadFields() {
        etStartX.setText(prefs.startX.toString())
        etStartY.setText(prefs.startY.toString())
        etFinishX.setText(prefs.finishX.toString())
        etFinishY.setText(prefs.finishY.toString())
        cbEnableAttack.isChecked = prefs.enableAttack
        etAttackX.setText(prefs.attackX.toString())
        etAttackY.setText(prefs.attackY.toString())
        etCycleDelay.setText(prefs.cycleDelayMs.toString())
        etRandomJitter.setText(prefs.randomJitterMs.toString())
    }

    private fun saveFields() {
        prefs.startX = etStartX.text.toString().toIntOrNull() ?: prefs.startX
        prefs.startY = etStartY.text.toString().toIntOrNull() ?: prefs.startY
        prefs.finishX = etFinishX.text.toString().toIntOrNull() ?: prefs.finishX
        prefs.finishY = etFinishY.text.toString().toIntOrNull() ?: prefs.finishY
        prefs.enableAttack = cbEnableAttack.isChecked
        prefs.attackX = etAttackX.text.toString().toIntOrNull() ?: prefs.attackX
        prefs.attackY = etAttackY.text.toString().toIntOrNull() ?: prefs.attackY
        prefs.cycleDelayMs = etCycleDelay.text.toString().toLongOrNull() ?: prefs.cycleDelayMs
        prefs.randomJitterMs = etRandomJitter.text.toString().toLongOrNull() ?: prefs.randomJitterMs
    }

    private fun updatePermissionStatus() {
        val overlayOk = Settings.canDrawOverlays(this)
        val accOk = AutoClickAccessibilityService.instance != null

        tvOverlayStatus.text = if (overlayOk) "Поверх окон: Разрешено" else "Поверх окон: Не разрешено"
        tvAccessibilityStatus.text = if (accOk) "Спец. возможности: Включено" else "Спец. возможности: Отключено"
    }
}
