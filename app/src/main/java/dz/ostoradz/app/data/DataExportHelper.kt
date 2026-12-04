package dz.ostoradz.app.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object DataExportHelper {
    /** Writes the JSON export to cache/exports/ and opens the Android share sheet. */
    fun shareJson(context: Context, json: String): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ostoradz-my-data.json")
        file.writeText(json, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "تصدير بياناتي").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
