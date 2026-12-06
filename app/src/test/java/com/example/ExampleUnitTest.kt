package com.example

import com.example.data.local.CloneInstanceEntity
import com.example.data.system.CloneSandboxManager
import com.example.data.system.FingerprintShieldScript
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    private fun sampleClone(desktopMode: Boolean = false) = CloneInstanceEntity(
        id = 1L,
        sourcePackageName = "com.instagram.android",
        sourceAppName = "Instagram",
        cloneNumber = 1,
        customLabel = "Instagram #1",
        badgeColorArgb = 0xFF00D4FFL,
        virtualAndroidId = "a1b2c3d4e5f60718",
        virtualDeviceProfile = "Pixel 9 Pro",
        virtualOsVersion = "15",
        virtualUserAgent = "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro Build/AP3A.240905.001) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6712.88 Mobile Safari/537.36",
        virtualCpuCores = 8,
        virtualRamGb = 12,
        virtualScreenWidth = 412,
        virtualScreenHeight = 915,
        virtualPixelRatio = 3.0f,
        virtualTimezone = "America/New_York",
        virtualLocale = "en-US",
        virtualGpuVendor = "ARM",
        virtualGpuRenderer = "Mali-G715",
        virtualCanvasSeed = 123456,
        antiFingerprintEnabled = true,
        blockWebRtc = true,
        blockSensors = true,
        isolateStorage = true,
        sandboxDirName = "clones/com.instagram.android/clone_001",
        webSandboxUrl = "https://www.instagram.com",
        desktopMode = desktopMode,
    )

    @Test
    fun desktopUserAgent_hidesMobileAndPreservesChromeVersion() {
        val mobileUa = sampleClone().virtualUserAgent
        val desktopUa = CloneSandboxManager.buildDesktopUserAgent(mobileUa, 123456)
        assertTrue(desktopUa.contains("Chrome/131.0."))
        assertFalse(desktopUa.contains("Android"))
        assertFalse(desktopUa.contains("Mobile"))
        assertFalse(desktopUa.contains("Pixel 9 Pro"))
    }

    @Test
    fun desktopModeScript_enforcesFullPageViewportAndDesktopFingerprint() {
        val js = FingerprintShieldScript.buildInjectionScript(
            clone = sampleClone(desktopMode = true),
            desktopMode = true,
        )
        assertTrue(js.contains("__mcDesktopViewportApplied"))
        assertTrue(js.contains("user-scalable=yes"))
        assertTrue(js.contains("mobile:false"))
        assertFalse(js.contains("Pixel 9 Pro"))
    }

    @Test
    fun shieldScript_blocksRealPhoneInfoAndPreservesZeroRects() {
        val js = FingerprintShieldScript.buildInjectionScript(
            clone = sampleClone(desktopMode = false),
            desktopMode = false,
        )
        assertTrue(js.contains("RTCPeerConnection"))
        assertTrue(js.contains("bluetooth"))
        assertTrue(js.contains("navigator.permissions"))
        assertTrue(js.contains("navigator.storage.estimate"))
        assertTrue(js.contains("speechSynthesis"))
        assertTrue(js.contains("window,'chrome'"))
        assertTrue(js.contains("if(r.width>0&&r.height>0)"))
    }
}
