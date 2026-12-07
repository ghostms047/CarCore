package com.carcore.commands

/** Permission set for a paired device. SYSTEM is never granted by default. */
data class DevicePermissions(
    val scopes: Set<PermissionScope>,
) {
    fun allows(scope: PermissionScope): Boolean = scope in scopes

    /** Serialised form used in the protocol and in local storage. */
    fun toWireList(): List<String> = PermissionScope.entries
        .filter { it in scopes }
        .map { it.wire }

    companion object {
        /** Default grants: everything except privileged SYSTEM actions. */
        val DEFAULT: DevicePermissions = DevicePermissions(
            setOf(
                PermissionScope.MEDIA,
                PermissionScope.NAVIGATION,
                PermissionScope.APPS,
                PermissionScope.THEMES,
                PermissionScope.REMOTE,
            ),
        )

        val ALL: DevicePermissions = DevicePermissions(PermissionScope.entries.toSet())

        fun fromWire(values: Collection<String>): DevicePermissions =
            DevicePermissions(
                values.mapNotNull { wire ->
                    PermissionScope.entries.firstOrNull { it.wire == wire }
                }.toSet(),
            )
    }
}

/**
 * Validates commands coming from the network against the registry and the
 * permissions of the calling device. No raw command string is ever trusted.
 */
object CommandRegistry {
    fun resolve(wire: String): CommandId? = CommandId.fromWire(wire)

    /**
     * @return null when the command may run, otherwise the denial outcome.
     */
    fun authorize(command: CommandId, permissions: DevicePermissions): CommandOutcome.Denied? =
        if (permissions.allows(command.scope)) {
            null
        } else {
            CommandOutcome.Denied("Device is not permitted to use ${command.scope.wire} commands")
        }
}
