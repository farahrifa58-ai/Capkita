package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.auth.AuthScreen
import com.example.ui.CapKitaApp
import com.example.ui.theme.CapKitaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private const val PREFS_NAME = "capkita_prefs"
private const val KEY_THEME_MODE = "theme_mode" // -1 = system, 0 = light, 1 = dark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initialMode = prefs.getInt(KEY_THEME_MODE, -1)

        setContent {
            var themeMode by remember { mutableIntStateOf(initialMode) }
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (themeMode) {
                0 -> false
                1 -> true
                else -> systemDark
            }

            val toggleTheme: () -> Unit = {
                val nextMode = if (isDarkTheme) 0 else 1
                themeMode = nextMode
                prefs.edit().putInt(KEY_THEME_MODE, nextMode).apply()
            }

            CapKitaTheme(darkTheme = isDarkTheme) {
                AppRoot(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = toggleTheme
                )
            }
        }
    }
}

@Composable
private fun AppRoot(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            CapKitaApp(
                user = user,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme
            )
        }
    }
}
