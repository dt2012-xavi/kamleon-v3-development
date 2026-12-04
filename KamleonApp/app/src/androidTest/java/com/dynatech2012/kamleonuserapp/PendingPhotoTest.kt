package com.dynatech2012.kamleonuserapp

import android.os.Bundle
import androidx.core.net.toUri
import com.dynatech2012.kamleonuserapp.utils.PendingPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Android may close the app while the camera is open: the address of the photo has to come back. */
class PendingPhotoTest {
    @Test fun thePhotoAddressSurvivesTheActivity() {
        val uri = "content://com.dynatech2012.kamleonuserapp.fileprovider/my_images/img_1.jpg".toUri()
        val saved = Bundle()
        PendingPhoto().apply { this.uri = uri }.save(saved)
        assertEquals(uri, PendingPhoto().apply { restore(saved) }.uri)
    }

    @Test fun withNothingSavedThereIsNoPhoto() {
        assertNull(PendingPhoto().apply { restore(null) }.uri)
        assertNull(PendingPhoto().apply { restore(Bundle()) }.uri)
    }
}
