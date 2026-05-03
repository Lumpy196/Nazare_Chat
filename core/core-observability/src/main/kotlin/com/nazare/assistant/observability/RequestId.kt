package com.nazare.assistant.observability

import com.nazare.assistant.common.generateRequestId
import kotlinx.coroutines.ThreadContextElement
import kotlin.coroutines.CoroutineContext

data class RequestId(val value: String = generateRequestId()) : ThreadContextElement<RequestId> {

    companion object Key : CoroutineContext.Key<RequestId>

    override val key: CoroutineContext.Key<RequestId> = Key

    override fun updateThreadContext(context: CoroutineContext): RequestId {
        return this
    }

    override fun restoreThreadContext(context: CoroutineContext, oldState: RequestId) {}
}
