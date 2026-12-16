package com.dokandar.app.testing

import com.dokandar.core.domain.model.AppLanguage
import com.dokandar.core.domain.repository.LanguageController
import com.dokandar.core.platform.PlatformModule
import dagger.Binds
import dagger.Module
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Robolectric does not recreate the activity when the per-app language changes, as Android does.
 * This records what the app asked for; [AppTest.applyPendingLanguage] then does what the system
 * would: switch the configuration's locale and recreate the activity.
 */
@Singleton
class RecordingLanguageController @Inject constructor() : LanguageController {
    var chosen: AppLanguage? = null
        private set
    var pending: AppLanguage? = null

    override fun current(): AppLanguage = chosen ?: AppLanguage.BANGLA

    override fun apply(language: AppLanguage) {
        chosen = language
        pending = language
    }

    override fun applyDefaultIfUnset() {
        if (chosen == null) chosen = AppLanguage.BANGLA
    }
}

@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [PlatformModule::class])
abstract class TestLanguageModule {
    @Binds
    abstract fun language(impl: RecordingLanguageController): LanguageController
}
