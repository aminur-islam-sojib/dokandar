package com.dokandar.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dokandar.app.ui.DokandarApp
import com.dokandar.core.designsystem.theme.Dk
import com.dokandar.core.designsystem.theme.DokandarTheme
import com.dokandar.core.domain.repository.LanguageController
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** AppCompatActivity, so a per-app language change recreates the screen in that language at once (F20). */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    @Inject
    lateinit var languages: LanguageController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // After super.onCreate, AppCompat has read any stored choice (Android 12 and older).
        languages.applyDefaultIfUnset()
        setContent {
            DokandarTheme {
                val launch by viewModel.launch.collectAsStateWithLifecycle()
                when (val l = launch) {
                    LaunchState.Loading -> Box(Modifier.fillMaxSize().background(Dk.colors.background))

                    // Chosen once: finishing onboarding navigates on from S02 itself.
                    is LaunchState.Ready -> {
                        val onboarding = remember { !l.onboardingDone }
                        DokandarApp(startWithOnboarding = onboarding)
                    }
                }
            }
        }
    }
}
