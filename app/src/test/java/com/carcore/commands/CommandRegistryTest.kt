package com.carcore.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandRegistryTest {

    @Test
    fun `tv remote exposes exactly 44 buttons`() {
        assertEquals(44, TvRemoteLayout.BUTTONS.size)
        assertEquals(TvRemoteLayout.EXPECTED_BUTTON_COUNT, TvRemoteLayout.BUTTONS.size)
    }

    @Test
    fun `button ids are unique`() {
        assertEquals(44, TvRemoteLayout.BUTTONS.map { it.id }.toSet().size)
    }

    @Test
    fun `every remote button uses a registered command`() {
        TvRemoteLayout.BUTTONS.forEach { button ->
            assertNotNull("No command for ${button.id}", CommandId.fromWire(button.command.wire))
            assertEquals(button.command, CommandId.fromWire(button.command.wire))
        }
    }

    @Test
    fun `every command has a stable wire name`() {
        val wires = CommandId.entries.map { it.wire }
        assertEquals(wires.size, wires.toSet().size)
        CommandId.entries.forEach { command ->
            assertEquals(command, CommandId.fromWire(command.wire.lowercase()))
        }
    }

    @Test
    fun `unknown command strings are rejected`() {
        assertNull(CommandId.fromWire("FORMAT_C"))
        assertNull(CommandId.fromWire(""))
    }

    @Test
    fun `default permissions allow media but not system`() {
        val permissions = DevicePermissions.DEFAULT
        assertTrue(permissions.allows(PermissionScope.MEDIA))
        assertTrue(permissions.allows(PermissionScope.REMOTE))
        assertEquals(false, permissions.allows(PermissionScope.SYSTEM))
        assertNotNull(CommandRegistry.authorize(CommandId.POWER, permissions))
        assertNull(CommandRegistry.authorize(CommandId.VOL_UP, permissions))
    }

    @Test
    fun `wire permissions round trip`() {
        val permissions = DevicePermissions.fromWire(listOf("media", "remote", "bogus"))
        assertEquals(setOf(PermissionScope.MEDIA, PermissionScope.REMOTE), permissions.scopes)
        assertEquals(listOf("media", "remote"), permissions.toWireList())
        assertEquals(PermissionScope.entries.toSet(), DevicePermissions.ALL.scopes)
    }
}
