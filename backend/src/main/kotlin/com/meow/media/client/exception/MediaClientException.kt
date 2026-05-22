package com.meow.media.client.exception

open class MediaClientException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class MediaClientDisabledException(
    message: String = "Media client is disabled by meow.media.enabled=false",
) : MediaClientException(message)

class MediaUnavailableException(message: String, cause: Throwable? = null) : MediaClientException(message, cause)

class MediaFrameException(message: String, cause: Throwable? = null) : MediaClientException(message, cause)
