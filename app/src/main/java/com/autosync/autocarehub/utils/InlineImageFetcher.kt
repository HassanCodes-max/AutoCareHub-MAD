package com.autosync.autocarehub.utils

import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import okio.Buffer
import java.io.IOException

/**
 * A photo stored inside a Firestore document as "data:image/jpeg;base64,..."
 * (the free-plan fallback, see StorageRepository).
 */
data class InlineImage(val dataUri: String)

/**
 * Performance: lets Coil decode inline photos on its background threads instead of the UI
 * thread. Before, every list row decoded its photo's Base64 text on the UI thread, on every
 * bind, before Coil could even check its memory cache.
 */
class InlineImageFetcher(private val data: InlineImage, private val options: Options) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val bytes = ImageCompressor.bytesOfDataUri(data.dataUri) ?: throw IOException("Not an inline JPEG")
        return SourceResult(
            source = ImageSource(Buffer().write(bytes), options.context),
            mimeType = "image/jpeg",
            dataSource = DataSource.MEMORY
        )
    }

    class Factory : Fetcher.Factory<InlineImage> {
        override fun create(data: InlineImage, options: Options, imageLoader: ImageLoader): Fetcher =
            InlineImageFetcher(data, options)
    }
}

/**
 * Memory-cache key for an inline photo, so a photo already on screen (or shown recently)
 * comes straight from Coil's memory cache without decoding anything.
 */
class InlineImageKeyer : Keyer<InlineImage> {
    override fun key(data: InlineImage, options: Options): String =
        "inline:${data.dataUri.length}:${data.dataUri.hashCode()}"
}
