package com.nidoham.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TerminalBootstrapInstallerTest {
    @Test
    fun selects32BitBootstrapFor32BitArmDevices() {
        assertEquals(
            "bootstrap-arm.zip",
            bootstrapAssetForAbis(arrayOf("armeabi-v7a")),
        )
    }

    @Test
    fun selects64BitBootstrapWhenDeviceSupportsBothArmAbis() {
        assertEquals(
            "bootstrap-aarch64.zip",
            bootstrapAssetForAbis(arrayOf("arm64-v8a", "armeabi-v7a")),
        )
    }

    @Test
    fun returnsNoBootstrapForUnsupportedAbis() {
        assertNull(
            bootstrapAssetForAbis(arrayOf("x86_64", "x86")),
        )
    }
}
