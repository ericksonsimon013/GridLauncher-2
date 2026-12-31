package com.teelee.gridlaunch

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Dedicated `CATEGORY_LAUNCHER` entry kept separate from [MainActivity]'s pure
 * `CATEGORY_HOME` filter so Android's RoleManager and gesture navigation treat
 * [MainActivity] strictly as the system Home task.
 */
class LauncherEntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            )
            putExtra(MainActivity.EXTRA_FROM_LAUNCHER_ICON, true)
        }
        startActivity(target)
        finish()
    }
}
