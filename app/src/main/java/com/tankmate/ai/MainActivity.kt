package com.tankmate.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 16f
        setOnClickListener { action() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
        }
        root.addView(TextView(this).apply {
            text = "TANKMATE AI\nWar Machines assistant"
            textSize = 25f
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "\nSetup: allow Accessibility, then open War Machines.\n\nThis starter build does not yet detect enemies or control battles automatically. Those actions need gameplay-screen analysis and device testing."
            textSize = 16f
            gravity = Gravity.CENTER
        })
        root.addView(button("1. Enable TankMate accessibility") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("2. Open War Machines") {
            val intent = packageManager.getLaunchIntentForPackage("com.fungames.battletanks")
            if (intent != null) startActivity(intent)
            else Toast.makeText(this, "War Machines app not found. Please open it manually.", Toast.LENGTH_LONG).show()
        })
        root.addView(button("3. Start / status") {
            val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            val active = enabled.contains(packageName)
            Toast.makeText(this, if (active) "Accessibility is enabled. Battle automation is not implemented in this build yet." else "First enable TankMate accessibility.", Toast.LENGTH_LONG).show()
        })
        setContentView(root)
    }
}
