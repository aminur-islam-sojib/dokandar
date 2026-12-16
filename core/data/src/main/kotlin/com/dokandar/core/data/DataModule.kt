package com.dokandar.core.data

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds repository implementations to the interfaces in :core:domain (from M1.2). */
@Module
@InstallIn(SingletonComponent::class)
object DataModule
