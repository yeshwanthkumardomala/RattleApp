package com.dyk.rattle.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.dyk.rattle.core.ReceiptInfo
import com.dyk.rattle.core.ReceiptParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume

/** Receipt photos (stored privately in files/receipts, downscaled JPEG) and on-device text scanning. */
object Receipts {
    fun dir(c: Context) = File(c.filesDir, "receipts").apply { mkdirs() }
    fun file(c: Context, name: String) = File(dir(c), name)

    /** A fresh camera target (TakePicture writes the full photo here). */
    fun cameraUri(c: Context): Uri {
        val f = File(File(c.cacheDir, "camera").apply { mkdirs() }, "shot.jpg")
        return FileProvider.getUriForFile(c, c.packageName + ".files", f)
    }

    /** Copies a picked/captured image into Rattle (max 1600 px, ~200 KB). Returns the stored file name. */
    fun store(c: Context, uri: Uri): String? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2
        var bmp = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: throw IllegalStateException("not an image")
        val rotation = c.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        val scale = 1600f / maxOf(bmp.width, bmp.height)
        if (scale < 1f || rotation != 0) {
            val m = Matrix().apply { if (scale < 1f) postScale(scale, scale); if (rotation != 0) postRotate(rotation.toFloat()) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        val name = UUID.randomUUID().toString() + ".jpg"
        file(c, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        name
    } catch (_: Exception) { null }

    fun delete(c: Context, name: String?) { if (!name.isNullOrBlank()) file(c, name).delete() }

    fun shareUri(c: Context, name: String): Uri = FileProvider.getUriForFile(c, c.packageName + ".files", file(c, name))

    /**
     * Reads the text on a receipt with Google's on-device text recognizer (runs offline; the model comes
     * with Google Play services, so it adds nothing to Rattle's size and works on every phone that has it).
     */
    suspend fun scan(c: Context, uri: Uri): Result<Pair<ReceiptInfo, String>> = suspendCancellableCoroutine { cont ->
        try {
            val image = InputImage.fromFilePath(c, uri)
            val rec = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            rec.process(image)
                .addOnSuccessListener { t -> rec.close(); cont.resume(Result.success(ReceiptParser.parse(t.text) to t.text)) }
                .addOnFailureListener { e ->
                    rec.close()
                    val msg = if ((e.message ?: "").contains("download", true) || (e.message ?: "").contains("unavailable", true))
                        "The text scanner is still downloading in Google Play services. Try again in a minute." else "Couldn't read this image."
                    cont.resume(Result.failure(IllegalStateException(msg)))
                }
        } catch (e: Exception) { cont.resume(Result.failure(IllegalStateException("Couldn't open this image."))) }
    }
}
