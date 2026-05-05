package com.nazare.assistant.network

import com.nazare.assistant.model.ChatError

class ChatException(val error: ChatError) : Exception(error.description)
