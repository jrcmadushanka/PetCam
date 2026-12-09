package com.civdevops.petcam.core.common

import javax.inject.Qualifier

/** Dispatcher for blocking I/O (MediaStore, files). Provided by the app's DI graph. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher
