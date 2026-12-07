package com.carcore.remote.pairing

import com.carcore.commands.DevicePermissions
import com.carcore.commands.PermissionScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PairingManagerTest {

    private lateinit var store: InMemoryDeviceStore
    private lateinit var pairing: PairingManager
    private var now = 1_000_000L
    private var tokenCounter = 0

    @Before
    fun setUp() {
        store = InMemoryDeviceStore()
        now = 1_000_000L
        tokenCounter = 0
        pairing = PairingManager(
            store = store,
            clock = { now },
            tokenFactory = { "token-${++tokenCounter}-" + "x".repeat(56) },
            deviceIdFactory = { "dev_${tokenCounter}" },
            codeFactory = { "123456" },
        )
    }

    @Test
    fun `successful pairing returns a usable token`() {
        assertEquals("123456", pairing.beginPairing())
        val result = pairing.pair("123456", "Mahan's Phone")
        assertTrue(result is PairingManager.PairResult.Success)
        val success = result as PairingManager.PairResult.Success
        assertEquals("Mahan's Phone", success.device.name)
        assertNotNull(pairing.authenticate(success.token))
    }

    @Test
    fun `only a hash of the token is stored`() {
        pairing.beginPairing()
        val success = pairing.pair("123456", "Phone") as PairingManager.PairResult.Success
        val device = store.all().single()
        assertNotEquals(success.token, device.tokenHash)
        assertEquals(64, device.tokenHash.length)
        assertEquals(Tokens.sha256(success.token), device.tokenHash)
    }

    @Test
    fun `wrong code is rejected`() {
        pairing.beginPairing()
        val result = pairing.pair("000000", "Phone")
        assertTrue(result is PairingManager.PairResult.Rejected)
        assertEquals(0, store.all().size)
    }

    @Test
    fun `pairing code expires`() {
        pairing.beginPairing()
        now += PairingManager.CODE_TTL_MS + 1
        assertNull(pairing.activeCode())
        assertEquals(false, pairing.isPairingOpen())
        val result = pairing.pair("123456", "Phone")
        assertTrue(result is PairingManager.PairResult.Rejected)
        assertTrue((result as PairingManager.PairResult.Rejected).reason.contains("expired"))
    }

    @Test
    fun `code is single use`() {
        pairing.beginPairing()
        assertTrue(pairing.pair("123456", "Phone") is PairingManager.PairResult.Success)
        assertTrue(pairing.pair("123456", "Other") is PairingManager.PairResult.Rejected)
        assertEquals(1, store.all().size)
    }

    @Test
    fun `too many failures lock the pairing window`() {
        pairing.beginPairing()
        repeat(PairingManager.MAX_FAILED_ATTEMPTS) {
            assertTrue(pairing.pair("999999", "Phone") is PairingManager.PairResult.Rejected)
        }
        val blocked = pairing.pair("123456", "Phone")
        assertTrue(blocked is PairingManager.PairResult.Rejected)
        assertTrue((blocked as PairingManager.PairResult.Rejected).reason.contains("Too many"))

        now += PairingManager.LOCKOUT_MS + 1
        assertTrue(pairing.pair("123456", "Phone") is PairingManager.PairResult.Success)
    }

    @Test
    fun `revoked device can no longer authenticate`() {
        pairing.beginPairing()
        val success = pairing.pair("123456", "Phone") as PairingManager.PairResult.Success
        assertNotNull(pairing.authenticate(success.token))
        pairing.revoke(success.device.id)
        assertNull(pairing.authenticate(success.token))
        assertEquals(0, pairing.devices().size)
    }

    @Test
    fun `short tokens are rejected without hashing`() {
        assertNull(pairing.authenticate("short"))
        assertNull(pairing.authenticate(""))
    }

    @Test
    fun `permissions can be changed after pairing`() {
        pairing.beginPairing()
        val success = pairing.pair("123456", "Phone") as PairingManager.PairResult.Success
        assertEquals(false, success.device.permissions.allows(PermissionScope.SYSTEM))
        val updated = pairing.setPermissions(
            success.device.id,
            DevicePermissions(DevicePermissions.DEFAULT.scopes + PermissionScope.SYSTEM),
        )
        assertNotNull(updated)
        assertTrue(updated!!.permissions.allows(PermissionScope.SYSTEM))
        assertNotNull(pairing.authenticate(success.token))
    }

    @Test
    fun `re-pairing resets elevated permissions`() {
        pairing.beginPairing()
        val success = pairing.pair("123456", "Phone") as PairingManager.PairResult.Success
        pairing.setPermissions(
            success.device.id,
            DevicePermissions(DevicePermissions.DEFAULT.scopes + PermissionScope.SYSTEM),
        )
        pairing.beginPairing()
        val again = pairing.pair("123456", "Phone", requestedDeviceId = success.device.id)
        assertTrue(again is PairingManager.PairResult.Success)
        assertEquals(
            false,
            (again as PairingManager.PairResult.Success).device.permissions.allows(PermissionScope.SYSTEM),
        )
    }

    @Test
    fun `authentication updates last seen`() {
        pairing.beginPairing()
        val success = pairing.pair("123456", "Phone") as PairingManager.PairResult.Success
        now += 12_000
        pairing.authenticate(success.token)
        assertEquals(now, store.all().single().lastSeenAt)
    }
}
