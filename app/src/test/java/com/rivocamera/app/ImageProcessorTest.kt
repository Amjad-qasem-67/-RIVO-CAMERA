package com.rivocamera.app

import com.rivocamera.app.data.FilterPreset
import com.rivocamera.app.data.ImageEditParams
import com.rivocamera.app.data.ShootingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageProcessorTest {

    @Test
    fun shootingModes_videoClassificationIsAccurate() {
        assertFalse(ShootingMode.PHOTO.isVideoMode)
        assertTrue(ShootingMode.VIDEO.isVideoMode)
        assertTrue(ShootingMode.SLOW_MOTION.isVideoMode)
        assertTrue(ShootingMode.TIME_LAPSE.isVideoMode)
        assertFalse(ShootingMode.PRO.isVideoMode)
        assertFalse(ShootingMode.PANORAMA.isVideoMode)
    }

    @Test
    fun defaultEditParams_useOriginalFilter() {
        val params = ImageEditParams()
        assertEquals(FilterPreset.ORIGINAL, params.filter)
        assertEquals(0f, params.brightness, 0.001f)
        assertEquals(1f, params.contrast, 0.001f)
        assertEquals(1f, params.saturation, 0.001f)
    }
}
