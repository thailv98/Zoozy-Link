package com.zoozy.link.core.common

/** Lightweight result type for operations that may fail with a user-presentable reason. */
sealed interface Outcome<out T> {
    data class Success<T>(val value: T) : Outcome<T>
    data class Failure(val reason: String) : Outcome<Nothing>
}
