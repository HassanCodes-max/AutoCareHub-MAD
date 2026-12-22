package com.autosync.autocarehub.utils

import androidx.annotation.StringRes
import com.autosync.autocarehub.R
import com.autosync.autocarehub.data.remote.NotSignedInException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.StorageException

/** An expected, user-facing problem (e.g. duplicate registration number). */
class AppException(@StringRes val messageRes: Int) : Exception()

/** Turns technical Firebase exceptions into friendly, translatable messages. */
object ErrorMapper {

    @StringRes
    fun toMessage(error: Throwable): Int = when (error) {
        is AppException -> error.messageRes
        is FirebaseAuthWeakPasswordException -> R.string.error_weak_password
        is FirebaseAuthUserCollisionException -> R.string.error_email_in_use
        is FirebaseAuthInvalidUserException ->
            if (error.errorCode == "ERROR_USER_DISABLED") R.string.error_account_disabled
            else R.string.error_invalid_credentials
        is FirebaseAuthInvalidCredentialsException -> R.string.error_invalid_credentials
        is FirebaseTooManyRequestsException -> R.string.error_too_many_requests
        is FirebaseNetworkException -> R.string.error_network
        is FirebaseFirestoreException -> when (error.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> R.string.error_permission_denied
            FirebaseFirestoreException.Code.UNAVAILABLE -> R.string.error_network
            FirebaseFirestoreException.Code.NOT_FOUND -> R.string.error_not_found
            FirebaseFirestoreException.Code.FAILED_PRECONDITION -> R.string.error_index_required
            else -> R.string.error_database
        }
        is StorageException -> when (error.errorCode) {
            StorageException.ERROR_NOT_AUTHORIZED -> R.string.error_storage_permission
            StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> R.string.error_network
            else -> R.string.error_upload_failed
        }
        is NotSignedInException -> R.string.error_session_expired
        is NoSuchElementException -> R.string.error_not_found
        else -> R.string.error_generic
    }
}
