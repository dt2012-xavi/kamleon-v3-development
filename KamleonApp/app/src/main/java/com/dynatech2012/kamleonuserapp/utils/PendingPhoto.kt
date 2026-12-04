package com.dynatech2012.kamleonuserapp.utils

import android.net.Uri
import android.os.Bundle
import androidx.core.net.toUri

/** Where the photo being taken is written, kept while the camera is in front of the app. */
class PendingPhoto {
    var uri: Uri? = null

    fun save(out: Bundle) = out.putString(KEY, uri?.toString())

    fun restore(saved: Bundle?) {
        uri = saved?.getString(KEY)?.toUri()
    }

    private companion object {
        const val KEY = "pendingPhotoUri"
    }
}
