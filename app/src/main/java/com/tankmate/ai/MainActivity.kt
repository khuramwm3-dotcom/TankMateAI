package com.tankmate.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 16f
        setOnClickListener { action() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("tankmate", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 18, 24, 18)
        }
        root.addView(TextView(this).apply {
            text = "TANKMATE AI\nWar Machines battle assistant"
            textSize = 24f
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "\nVideo-based controls: minimap enemy markers, aim, fire and battle-result Continue detection. Keep the game in landscape."
            textSize = 14f
            gravity = Gravity.CENTER
        })
        val ignored = EditText(this).apply {
            hint = "Ignore player names (comma separated)"
            setText(prefs.getString("ignored_names", ""))
            textSize = 15f
        }
        root.addView(ignored)
        root.addView(button("Save ignored names") {
            prefs.edit().putString("ignored_names", ignored.text.toString()).apply()
            Toast.makeText(this, "Ignored names saved", Toast.LENGTH_SHORT).show()
        })
        root.addView(button("1. Enable TankMate accessibility") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("2. Open War Machines") {
            val intent = packageManager.getLaunchIntentForPackage("com.fungames.battletanks")
            if (intent != null) startActivity(intent)
            else Toast.makeText(this, "War Machines not found. Open it manually.", Toast.LENGTH_LONG).show()
        })
        root.addView(button("3. START TANKMATE") {
            prefs.edit().putString("ignored_names", ignored.text.toString()).apply()
            val service = TankMateAccessibilityService.instance
            if (service != null) {
                service.startAutomation()
                Toast.makeText(this, "TankMate started. Keep War Machines open.", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Enable TankMate accessibility first, then return here.", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })
        root.addView(button("STOP TANKMATE") {
            TankMateAccessibilityService.instance?.stopAutomation()
            Toast.makeText(this, "TankMate stopped", Toast.LENGTH_SHORT).show()
        })
        setContentView(root)
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}
