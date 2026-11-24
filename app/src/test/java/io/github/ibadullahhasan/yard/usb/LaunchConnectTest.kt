package io.github.ibadullahhasan.yard.usb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LaunchConnectTest {
    @Test
    fun connectFiresOnceAtFiveSeconds() {
        val launch = LaunchConnect()
        assertFalse(launch.ready(4_999L))
        assertTrue(launch.ready(5_000L))
        assertFalse(launch.ready(5_000L))
        assertFalse(launch.ready(10_000L))
    }
}
