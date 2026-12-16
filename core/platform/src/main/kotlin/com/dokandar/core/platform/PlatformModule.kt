package com.dokandar.core.platform

import com.dokandar.core.domain.repository.LanguageController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Android-specific implementations of :core:domain interfaces. */
@Module
@InstallIn(SingletonComponent::class)
abstract class PlatformModule {
    @Binds
    internal abstract fun language(impl: AppCompatLanguageController): LanguageController
}
