package com.dokandar.app.testing

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import com.dokandar.app.MainActivity
import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.repository.BusinessRepository
import com.dokandar.core.domain.repository.SettingsRepository
import com.github.takahirom.roborazzi.captureRoboImage
import dagger.hilt.android.testing.HiltAndroidRule
import javax.inject.Inject
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.robolectric.RuntimeEnvironment

/**
 * The whole app under Robolectric with the real Hilt graph, except an in-memory database
 * (TestDatabaseModule). Subclasses are @HiltAndroidTest and run on HiltTestApplication.
 */
abstract class AppTest(private val theme: String) {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    @Inject
    lateinit var settings: SettingsRepository

    @Inject
    lateinit var businesses: BusinessRepository

    @Inject
    lateinit var languages: RecordingLanguageController

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun inject() {
        hilt.inject()
    }

    @After
    fun close() {
        scenario?.close()
    }

    protected fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
    }

    /** What Android does after a per-app language change: new locale, activity recreated. */
    protected fun applyPendingLanguage() {
        val language = checkNotNull(languages.pending) { "The app asked for no language change" }
        languages.pending = null
        RuntimeEnvironment.setQualifiers(if (language == AppLanguage.ENGLISH) "+en" else "+bn")
        scenario!!.recreate()
        compose.waitForIdle()
    }

    protected fun shot(name: String) {
        compose.onRoot().captureRoboImage("build/screenshots/$name-$theme.png")
    }
}
