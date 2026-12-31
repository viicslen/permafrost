package io.github.viicslen.permafrost

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.viicslen.permafrost.ui.PermafrostScreen
import io.github.viicslen.permafrost.ui.PermafrostTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { PermafrostTheme { PermafrostScreen() } }
    }
}
