package com.gooseco.myliftsquad

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.mlkit.common.sdkinternal.MlKitContext
import org.junit.Before
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** No orientation lock: rotating or resizing must not recreate the activity (and lose state). */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-port")
class RotationTest {

    @Before
    fun setUp() {
        // On a device ML Kit (the share-code scanner) starts from a content
        // provider at app launch; Robolectric doesn't run those.
        MlKitContext.initializeIfNeeded(ApplicationProvider.getApplicationContext())
    }

    @Test
    fun rotation_doesNotRecreateTheActivity() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val before = controller.get()

        RuntimeEnvironment.setQualifiers("w891dp-h411dp-land")
        controller.configurationChange()
        shadowOf(Looper.getMainLooper()).idle()

        assertSame(before, controller.get())
        assertFalse(controller.get().isFinishing)
    }
}
