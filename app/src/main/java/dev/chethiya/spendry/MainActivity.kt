package dev.chethiya.spendry

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.chethiya.spendry.ui.SpendryApp
import dev.chethiya.spendry.ui.SpendryTheme

class MainActivity : ComponentActivity() {
    private val model: Model by viewModels { viewModelFactory { initializer { Model((application as App).store) } } }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) read(intent)
        setContent { SpendryTheme { SpendryApp(model) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    override fun onResume() {
        super.onResume()
        model.wake()
    }

    /** The shortcut behind a long press on the app icon. */
    private fun read(intent: Intent) {
        if (intent.action == "dev.chethiya.spendry.ADD") model.open(Screen.Edit(null))
    }
}
