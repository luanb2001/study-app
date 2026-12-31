package com.example.myapplication

import com.example.myapplication.core.data.remote.ServerWakeUp
import android.app.PictureInPictureParams
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.myapplication.core.data.APP_PREFERENCES_NAME
import com.example.myapplication.core.data.AppLanguage
import com.example.myapplication.core.data.AppLanguageStore
import com.example.myapplication.core.data.AppThemeMode
import com.example.myapplication.core.data.THEME_MODE_PREFERENCE_KEY
import com.example.myapplication.ui.theme.StudyTheme

class MainActivity : ComponentActivity() {
    private var pomodoroRunning = false
    private var pipMode by mutableStateOf(false)
    private var language by mutableStateOf(AppLanguage.SYSTEM)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageStore.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ServerWakeUp.watchNetwork(this)
        enableEdgeToEdge()

        setContent {
            val preferences = remember {
                super.getSharedPreferences(APP_PREFERENCES_NAME, Context.MODE_PRIVATE)
            }
            var themeMode by remember {
                mutableStateOf(
                    AppThemeMode.fromPreference(
                        preferences.getString(THEME_MODE_PREFERENCE_KEY, null)
                    )
                )
            }
            val systemDarkTheme = isSystemInDarkTheme()
            StudyTheme(
                darkTheme = themeMode.isDark(systemDarkTheme)
            ) {
                StudyApp(
                    themeMode = themeMode,
                    language = this@MainActivity.language,
                    isInPictureInPictureMode = this@MainActivity.pipMode,
                    onPomodoroRunningChange = ::updatePomodoroRunning,
                    onThemeModeChange = { mode ->
                        preferences.edit()
                            .putString(THEME_MODE_PREFERENCE_KEY, mode.preferenceValue)
                            .apply()
                        themeMode = mode
                    },
                    onLanguageChange = ::updateLanguage
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The language can also be changed in the Android settings while the app is open.
        this@MainActivity.language = AppLanguageStore.current(this)
    }

    private fun updateLanguage(language: AppLanguage) {

        if (language == this@MainActivity.language) return

        this@MainActivity.language = language

        if (AppLanguageStore.select(this, language)) super.recreate()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()

        if (this@MainActivity.pomodoroRunning && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            super.enterPictureInPictureMode(this.pictureInPictureParams(autoEnter = false))
        }

    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        this@MainActivity.pipMode = isInPictureInPictureMode
    }

    private fun updatePomodoroRunning(isRunning: Boolean) {
        this@MainActivity.pomodoroRunning = isRunning

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            super.setPictureInPictureParams(this.pictureInPictureParams(autoEnter = isRunning))
        }

    }

    private fun pictureInPictureParams(autoEnter: Boolean): PictureInPictureParams =
        PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .apply {

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setAutoEnterEnabled(autoEnter)
                }

            }
            .build()
}
