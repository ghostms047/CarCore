package com.carcore.remote.pairing

import com.carcore.commands.DevicePermissions
import java.security.SecureRandom

/**
 * Local-only pairing:
 *
 *  1. The head unit shows a 6 digit code, valid for [CODE_TTL_MS].
 *  2. The phone posts the code to `/api/pair` (or over WebSocket).
 *  3. On success a random 256 bit session token is returned; only its SHA-256
 *     hash is persisted. Tokens can be revoked (device removal).
 *
 * Brute force protection: at most [MAX_FAILED_ATTEMPTS] wrong codes inside
 * [ATTEMPT_WINDOW_MS] close pairing until a new code is generated.
 */
class PairingManager(
    private val store: DeviceStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val tokenFactory: () -> String = Tokens::newToken,
    private val deviceIdFactory: () -> String = Tokens::newDeviceId,
    private val codeFactory: () -> String = { "%06d".format(SecureRandom().nextInt(1_000_000)) },
    private val onAudit: (String) -> Unit = {},
) {

    sealed class PairResult {
        data class Success(val device: PairedDevice, val token: String) : PairResult()
        data class Rejected(val reason: String) : PairResult()
    }

    private var currentCode: String? = null
    private var codeCreatedAt: Long = 0L
    private var failedAttempts = 0
    private var failedWindowStart = 0L
    private var blockedUntil = 0L

    private val lock = Any()

    /** Starts a fresh pairing window and returns the displayed code. */
    fun beginPairing(): String = synchronized(lock) {
        val code = codeFactory()
        currentCode = code
        codeCreatedAt = clock()
        failedAttempts = 0
        code
    }

    fun cancelPairing() = synchronized(lock) {
        currentCode = null
        codeCreatedAt = 0L
    }

    fun activeCode(): String? = synchronized(lock) {
        val code = currentCode ?: return null
        if (isExpired(clock())) {
            null
        } else {
            code
        }
    }

    fun isPairingOpen(): Boolean = activeCode() != null

    fun pair(
        code: String,
        deviceName: String,
        requestedDeviceId: String? = null,
    ): PairResult = synchronized(lock) {
        val now = clock()
        if (now < blockedUntil) {
            return PairResult.Rejected("Too many failed attempts, try again shortly")
        }
        val active = currentCode
        if (active == null || isExpired(now)) {
            currentCode = null
            return PairResult.Rejected("Pairing code expired")
        }
        if (code.trim() != active) {
            registerFailure(now)
            onAudit("Rejected pairing attempt")
            return PairResult.Rejected("Incorrect pairing code")
        }

        val token = tokenFactory()
        val deviceId = requestedDeviceId?.takeIf { it.length in 4..64 } ?: deviceIdFactory()
        // Re-pairing always starts from the default grants: elevated scopes such
        // as SYSTEM must be re-approved on the head unit after every pairing.
        val device = PairedDevice(
            id = deviceId,
            name = deviceName.ifBlank { "Phone" }.take(64),
            tokenHash = Tokens.sha256(token),
            permissions = DevicePermissions.DEFAULT,
            pairedAt = now,
            lastSeenAt = now,
        )
        store.upsert(device)
        currentCode = null
        failedAttempts = 0
        onAudit("Paired ${device.name}")
        return PairResult.Success(device, token)
    }

    /** Resolves a bearer token to a paired device, or null. */
    fun authenticate(token: String): PairedDevice? {
        if (token.length < 32) return null
        val device = store.findByTokenHash(Tokens.sha256(token)) ?: return null
        store.updateLastSeen(device.id, clock())
        return device
    }

    fun revoke(deviceId: String) {
        store.remove(deviceId)
        onAudit("Revoked device $deviceId")
    }

    fun devices(): List<PairedDevice> = store.all()

    fun setPermissions(deviceId: String, permissions: DevicePermissions): PairedDevice? {
        val device = store.findByDeviceId(deviceId) ?: return null
        val updated = device.copy(permissions = permissions)
        store.upsert(updated)
        return updated
    }

    private fun isExpired(now: Long): Boolean = now - codeCreatedAt > CODE_TTL_MS

    private fun registerFailure(now: Long) {
        if (now - failedWindowStart > ATTEMPT_WINDOW_MS) {
            failedWindowStart = now
            failedAttempts = 0
        }
        failedAttempts++
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            blockedUntil = now + LOCKOUT_MS
            failedAttempts = 0
            failedWindowStart = now
        }
    }

    companion object {
        const val CODE_TTL_MS = 5 * 60 * 1000L
        const val MAX_FAILED_ATTEMPTS = 5
        const val ATTEMPT_WINDOW_MS = 60 * 1000L
        const val LOCKOUT_MS = 60 * 1000L
    }
}
