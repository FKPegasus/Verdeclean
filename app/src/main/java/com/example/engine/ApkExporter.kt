package com.example.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ApkExporter {
    suspend fun exportApk(
        context: Context,
        sourceDir: String,
        targetUri: Uri
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(sourceDir)
            require(src.exists() && src.canRead()) { "No se pudo leer el archivo APK." }
            var copied = 0L
            src.inputStream().use { input ->
                val out = context.contentResolver.openOutputStream(targetUri)
                    ?: error("No se pudo abrir el destino para guardar el APK.")
                out.use { output ->
                    copied = input.copyTo(output, bufferSize = 32 * 1024)
                }
            }
            copied
        }
    }
}
