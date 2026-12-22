package com.autosync.autocarehub.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.remote.FirebaseProvider
import com.autosync.autocarehub.utils.AppException
import com.autosync.autocarehub.utils.ImageCompressor
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Saves photos for vehicles, profiles and receipts.
 *
 * 1. Firebase Storage first (needs the Blaze plan): files live under users/{uid}/... so
 *    Storage rules can restrict them to their owner, and the HTTPS download URL is saved.
 * 2. If Storage is not available (the free Spark plan has no Storage bucket) or the upload
 *    fails, a small JPEG is saved INSIDE the Firestore document as a data URI. Sizes are
 *    capped per kind so documents stay far below Firestore's 1 MiB limit, and Firestore rules
 *    accept only "data:image/jpeg;base64,..." strings up to that cap.
 *
 * If both fail, an [AppException] is thrown, so the screen stays open and shows an error
 * instead of claiming the photo was saved.
 */
class StorageRepository {

    /** Size limits for the in-document fallback. Max chars must stay below the rules' limit. */
    enum class ImageKind(val maxSide: Int, val maxChars: Int) {
        PROFILE(320, 60_000),
        VEHICLE(800, 160_000),
        RECEIPT(1100, 300_000)
    }

    /** @return the value to store in the document: an https:// URL or a data:image/jpeg URI. */
    suspend fun saveImage(
        context: Context,
        uri: Uri,
        path: String,
        kind: ImageKind,
        onProgress: (Int) -> Unit = {}
    ): String {
        if (!storageUnavailable) {
            try {
                return withTimeout(STORAGE_TIMEOUT_MS) { uploadImage(context, uri, path, onProgress) }
            } catch (e: Exception) {
                // withTimeout's TimeoutCancellationException is a CancellationException too:
                // only a real cancellation (screen closed) is re-thrown.
                if (e is CancellationException && e !is kotlinx.coroutines.TimeoutCancellationException) throw e
                Log.w(TAG, "Storage upload failed, saving a compact copy in Firestore instead", e)
                storageUnavailable = true // do not wait for Storage again in this app session
            }
        }
        return try {
            withContext(Dispatchers.IO) {
                ImageCompressor.inlineDataUri(context, uri, kind.maxSide, kind.maxChars)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not prepare the image", e)
            throw AppException(R.string.error_image_save)
        }
    }

    /**
     * Shrinks the picked image to a JPEG (max 1280 px) and uploads it.
     * @return the HTTPS download URL that is saved in the Firestore document.
     */
    private suspend fun uploadImage(
        context: Context,
        uri: Uri,
        path: String,
        onProgress: (Int) -> Unit
    ): String {
        val bytes = withContext(Dispatchers.IO) { ImageCompressor.compress(context, uri) }
        val storage = FirebaseProvider.storage.apply {
            maxUploadRetryTimeMillis = STORAGE_TIMEOUT_MS
            maxOperationRetryTimeMillis = STORAGE_TIMEOUT_MS
        }
        val ref = storage.reference.child(path)
        val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
        val task = ref.putBytes(bytes, metadata)
        task.addOnProgressListener { snapshot ->
            if (snapshot.totalByteCount > 0) {
                onProgress((100 * snapshot.bytesTransferred / snapshot.totalByteCount).toInt())
            }
        }
        try {
            task.await()
        } catch (e: CancellationException) {
            task.cancel()
            throw e
        }
        return ref.downloadUrl.await().toString()
    }

    /** Best-effort delete: a missing file must not stop the record from being deleted. */
    suspend fun deleteByUrl(url: String) {
        if (ImageCompressor.isDataUri(url)) return // stored inside the document: deleted with it
        try {
            FirebaseProvider.storage.getReferenceFromUrl(url).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // File already gone or Storage not enabled - nothing else to do.
        }
    }

    companion object {
        private const val TAG = "StorageRepository"
        private const val STORAGE_TIMEOUT_MS = 20_000L

        /** Set after the first failed upload so later saves go straight to the fallback. */
        @Volatile
        private var storageUnavailable = false

        fun vehiclePhotoPath(uid: String, vehicleId: String) = "users/$uid/vehicles/$vehicleId/photo.jpg"
        fun profilePhotoPath(uid: String) = "users/$uid/profile/avatar.jpg"
        fun receiptPath(uid: String, expenseId: String) = "users/$uid/receipts/$expenseId.jpg"
    }
}
