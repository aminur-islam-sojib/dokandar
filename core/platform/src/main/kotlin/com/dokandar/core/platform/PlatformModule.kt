package com.dokandar.core.platform

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds PDF, sharing, photos, backup, Drive and biometrics implementations (from M3 onwards). */
@Module
@InstallIn(SingletonComponent::class)
object PlatformModule
