package com.nazare.assistant.common

import java.util.UUID

fun generateRequestId(): String = UUID.randomUUID().toString()

fun String.truncate(maxLength: Int): String =
    if (length > maxLength) take(maxLength) + "..." else this
