package com.dokandar.core.platform

import com.dokandar.core.domain.repository.ContactReader
import com.dokandar.core.domain.repository.LanguageController
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.repository.ReceiptImages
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

/**
 * Contact picker and photo storage. Kept apart from [PlatformModule] so whole-app tests can swap
 * the language controller and still use these.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class DeviceInputModule {
    @Binds
    internal abstract fun contacts(impl: AndroidContactReader): ContactReader

    @Binds
    internal abstract fun photos(impl: AndroidPhotoStore): PhotoStore

    @Binds
    internal abstract fun receipts(impl: AndroidReceiptImages): ReceiptImages
}
