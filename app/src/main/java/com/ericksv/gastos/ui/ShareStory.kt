package com.ericksv.gastos.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.YearMonth

/** Guarda la imagen en la caché de la app y abre el menú de compartir. Solo la recibe la app que se elija. */
suspend fun shareStory(context: Context, image: ImageBitmap, month: YearMonth) {
    val file = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "compartir").apply { deleteRecursively(); mkdirs() }
        File(folder, "mi-${month.monthName()}.png").also { target ->
            val bitmap = image.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false)
            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.compartir", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        // Hace falta para que el menú pueda mostrar la vista previa.
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Compartir mi ${month.monthName()}"))
}
