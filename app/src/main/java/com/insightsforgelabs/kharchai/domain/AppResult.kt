package com.insightsforgelabs.kharchai.domain

/**
 * Structured error & recovery contract.
 * Every risky operation returns AppResult instead of throwing or silently swallowing:
 * callers decide recovery, failures always carry context about WHERE they happened.
 */
sealed interface AppResult<out T> {
    data class Ok<T>(val value: T) : AppResult<T>
    data class Err(val cause: Throwable, val context: String) : AppResult<Nothing>
}

inline fun <T> runCatchingCtx(context: String, block: () -> T): AppResult<T> =
    try {
        AppResult.Ok(block())
    } catch (t: Throwable) {
        AppResult.Err(t, context)
    }

fun <T> AppResult<T>.orNull(): T? = (this as? AppResult.Ok)?.value

fun <T> AppResult<T>.errorOrNull(): AppResult.Err? = this as? AppResult.Err
