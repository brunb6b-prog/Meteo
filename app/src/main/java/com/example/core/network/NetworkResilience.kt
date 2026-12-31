package com.example.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight, zero-logging network resilience helpers:
 * - Exponential backoff retry for transient failures (IO / timeouts / 429 / 5xx).
 * - Per-service circuit breaker to avoid draining battery when an upstream API is down.
 */
class ServiceCircuitBreaker(
    private val failureThreshold: Int = 3,
    private val openCooldownMs: Long = 2L * 60L * 1000L, // 2 minutes
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private data class ServiceState(
        val consecutiveFailures: Int = 0,
        val openedAtMs: Long? = null
    )

    private val states = ConcurrentHashMap<String, ServiceState>()

    fun allowRequest(serviceKey: String): Boolean {
        val state = states[serviceKey] ?: return true
        val openedAt = state.openedAtMs ?: return true
        val elapsed = clockMs() - openedAt
        // After cooldown elapses, allow a half-open probe request.
        return elapsed >= openCooldownMs
    }

    fun recordSuccess(serviceKey: String) {
        states.remove(serviceKey)
    }

    fun recordFailure(serviceKey: String) {
        val now = clockMs()
        states.compute(serviceKey) { _, prev ->
            val currentFailures = (prev?.consecutiveFailures ?: 0) + 1
            if (currentFailures >= failureThreshold) {
                ServiceState(consecutiveFailures = currentFailures, openedAtMs = now)
            } else {
                ServiceState(consecutiveFailures = currentFailures, openedAtMs = null)
            }
        }
    }

    fun isOpen(serviceKey: String): Boolean = !allowRequest(serviceKey)

    fun reset(serviceKey: String? = null) {
        if (serviceKey == null) states.clear() else states.remove(serviceKey)
    }
}

class CircuitOpenException(val serviceKey: String) :
    IOException("Service temporarily paused after repeated failures: $serviceKey")

object NetworkResilience {

    val defaultBreaker = ServiceCircuitBreaker()

    fun isTransientFailure(error: Throwable): Boolean = when (error) {
        is CancellationException -> false
        is CircuitOpenException -> false
        is HttpException -> error.code() == 429 || error.code() in 500..599
        is IOException -> true
        else -> false
    }

    suspend fun <T> execute(
        serviceKey: String,
        maxAttempts: Int = 2,
        initialDelayMs: Long = 350L,
        breaker: ServiceCircuitBreaker = defaultBreaker,
        delayFn: suspend (Long) -> Unit = { delay(it) },
        block: suspend () -> T
    ): T {
        if (!breaker.allowRequest(serviceKey)) {
            throw CircuitOpenException(serviceKey)
        }

        val attempts = maxAttempts.coerceAtLeast(1)
        var lastError: Throwable? = null
        var currentDelay = initialDelayMs.coerceAtLeast(0L)

        for (attempt in 1..attempts) {
            try {
                val result = block()
                breaker.recordSuccess(serviceKey)
                return result
            } catch (ce: CancellationException) {
                throw ce
            } catch (error: Throwable) {
                lastError = error
                val canRetry = attempt < attempts && isTransientFailure(error)
                if (!canRetry) {
                    if (isTransientFailure(error)) {
                        breaker.recordFailure(serviceKey)
                    }
                    throw error
                }
                if (currentDelay > 0L) {
                    val jitterFactor = 0.85 + (Math.random() * 0.30)
                    val jitteredDelay = (currentDelay * jitterFactor).toLong().coerceAtLeast(1L)
                    delayFn(jitteredDelay)
                    currentDelay = (currentDelay * 2L).coerceAtMost(2_000L)
                }
            }
        }

        val finalError = lastError ?: IOException("Unexpected network failure")
        if (isTransientFailure(finalError)) {
            breaker.recordFailure(serviceKey)
        }
        throw finalError
    }
}
