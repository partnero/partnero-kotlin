package com.partnero

/** Marks API for the Partnero React Native and Flutter wrappers. Apps should not use it. */
@RequiresOptIn(message = "For the Partnero React Native and Flutter wrappers only.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION)
public annotation class PartneroWrapperApi
