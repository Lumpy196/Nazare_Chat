package com.nazare.assistant.network

import com.nazare.assistant.model.ProviderId
import dagger.MapKey
import kotlin.reflect.KClass

@MapKey
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class ProviderKey(val value: ProviderId)
