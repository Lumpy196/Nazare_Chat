package com.nazare.assistant.observability

import com.nazare.assistant.common.NazareLog
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ObservabilityModule {

    @Binds
    abstract fun bindLogger(logger: NazareLogger): NazareLog
}
