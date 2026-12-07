package com.carcore.core

import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.SocketException

/** Finds the address the phone should connect to. No cloud lookup is involved. */
object NetworkInfo {

    /**
     * First non-loopback IPv4 address of an up interface, or null when the unit
     * is not on a network. This is what the pairing screen displays.
     */
    fun lanAddress(): String? = try {
        NetworkInterface.getNetworkInterfaces()
            ?.asSequence()
            ?.filter { it.isUp && !it.isLoopback }
            ?.flatMap { it.inetAddresses.asSequence() }
            ?.filterIsInstance<Inet4Address>()
            ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    } catch (e: SocketException) {
        null
    }

    fun isNetworkAvailable(): Boolean = lanAddress() != null
}
