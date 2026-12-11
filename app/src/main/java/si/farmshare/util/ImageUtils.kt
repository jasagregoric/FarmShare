package si.farmshare.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import android.widget.ImageView
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import si.farmshare.FarmShareApp
import si.farmshare.R
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Product photos are stored as a downscaled JPEG in Base64 directly in the Firestore document.
 * This way the app doesn't need Firebase Storage (which requires the paid Blaze plan).
 * The image is scaled down to at most 800 px, about 100 KB (the document limit is 1 MB).
 */
object ImageUtils {

    private const val MAX_SIZE = 800
    private const val QUALITY = 70

    private val cache = object : LruCache<Int, Bitmap>(20 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap) = value.byteCount
    }

    suspend fun uriToBase64(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        // 1. Read only the image size.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

        // 2. Load a downsampled image.
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIZE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw IllegalStateException(FarmShareApp.strings.getString(R.string.err_image))

        // 3. Fix the orientation (camera photos often have a rotation in EXIF).
        val rotation = resolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        // 4. Scale down to MAX_SIZE and rotate.
        val scale = MAX_SIZE.toFloat() / max(bitmap.width, bitmap.height)
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            if (rotation != 0f) postRotate(rotation)
        }
        bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun decode(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        val key = base64.hashCode()
        cache.get(key)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { cache.put(key, it) }
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    fun show(imageView: ImageView, base64: String) {
        val bmp = decode(base64)
        if (bmp != null) {
            imageView.scaleType = ImageView.ScaleType.CENTER_CROP
            imageView.setImageBitmap(bmp)
        } else {
            imageView.scaleType = ImageView.ScaleType.CENTER
            imageView.setImageResource(R.drawable.ic_eco)
        }
    }
}
