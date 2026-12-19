package app.aaral.vault.drive

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

/**
 * Minimal Google Drive REST client for the appDataFolder, using only
 * HttpURLConnection (no Drive client library). The access token comes
 * from the Google Identity AuthorizationClient flow in MainActivity
 * and is never persisted by Aaral.
 *
 * Only the encrypted backup file is ever transferred. Uploads stream
 * from a temp file so a large vault never sits in memory.
 */
class DriveClient(private val accessToken: String) {

    data class RemoteBackup(
        val id: String,
        val modifiedTime: String?,
        val size: Long
    )

    class DriveException(val httpCode: Int, message: String) :
        IOException("Drive HTTP $httpCode: $message")

    /** Finds the backup in appDataFolder, or null if there is none. */
    fun findBackup(): RemoteBackup? {
        val q = URLEncoder.encode(
            "name = '${DriveConfig.BACKUP_NAME}' and trashed = false", "UTF-8")
        val url = "$API/files?spaces=appDataFolder&q=$q" +
            "&fields=files(id,name,modifiedTime,size)&pageSize=10"
        val json = JSONObject(request("GET", url))
        val files = json.optJSONArray("files") ?: return null
        if (files.length() == 0) return null
        // Newest first is not guaranteed; pick the latest modifiedTime.
        var best: RemoteBackup? = null
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            val candidate = RemoteBackup(
                id = f.getString("id"),
                modifiedTime = f.optString("modifiedTime").ifEmpty { null },
                size = f.optString("size").toLongOrNull() ?: 0L
            )
            if (best == null ||
                (candidate.modifiedTime ?: "") > (best.modifiedTime ?: "")
            ) best = candidate
        }
        return best
    }

    /**
     * Uploads [file] as the backup, replacing the existing one when
     * [existingId] is known. Returns the Drive file id.
     */
    fun uploadBackup(file: File, existingId: String?): String {
        return if (existingId != null) {
            val url = "$UPLOAD/files/$existingId?uploadType=media"
            val json = JSONObject(request(
                "PATCH", url, contentType = "application/octet-stream",
                body = { out -> copyFile(file, out) },
                contentLength = file.length()))
            json.optString("id").ifEmpty { existingId }
        } else {
            // Multipart create inside appDataFolder.
            val boundary = "aaral-${System.nanoTime()}"
            val metadata = JSONObject()
                .put("name", DriveConfig.BACKUP_NAME)
                .put("parents", org.json.JSONArray().put("appDataFolder"))
                .toString()
            val head = "--$boundary\r\n" +
                "Content-Type: application/json; charset=UTF-8\r\n\r\n" +
                metadata + "\r\n--$boundary\r\n" +
                "Content-Type: application/octet-stream\r\n\r\n"
            val tail = "\r\n--$boundary--\r\n"
            val length = head.toByteArray(Charsets.UTF_8).size +
                file.length() + tail.toByteArray(Charsets.UTF_8).size
            val json = JSONObject(request(
                "POST", "$UPLOAD/files?uploadType=multipart",
                contentType = "multipart/related; boundary=$boundary",
                body = { out ->
                    out.write(head.toByteArray(Charsets.UTF_8))
                    copyFile(file, out)
                    out.write(tail.toByteArray(Charsets.UTF_8))
                },
                contentLength = length))
            json.getString("id")
        }
    }

    /** Downloads the backup into [dest] (a temp file). Returns bytes. */
    fun downloadBackup(id: String, dest: File): Long {
        val conn = open("GET", "$API/files/$id?alt=media")
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw DriveException(code, errorBody(conn))
            var total = 0L
            conn.inputStream.use { input ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        total += n
                    }
                    out.flush()
                }
            }
            return total
        } finally {
            conn.disconnect()
        }
    }

    /** Permanently deletes the cloud backup (purge). */
    fun deleteBackup(id: String) {
        request("DELETE", "$API/files/$id")
    }

    /**
     * Email of the Google account this token belongs to, via Drive's
     * about endpoint, so Settings can show which account is
     * connected. Best-effort and display-only: callers treat any
     * failure as "unknown" and never block a backup on it.
     */
    fun accountEmail(): String? {
        val fields = URLEncoder.encode(
            "user(emailAddress,displayName)", "UTF-8")
        val json = request("GET", "$API/about?fields=$fields")
        return DriveConfig.parseAccountEmail(json)
    }

    // ---- plumbing -----------------------------------------------------------

    private fun copyFile(file: File, out: OutputStream) {
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
            }
        }
    }

    private fun open(method: String, url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.setRequestProperty("Authorization", "Bearer $accessToken")
        conn.connectTimeout = 30_000
        conn.readTimeout = 120_000
        conn.instanceFollowRedirects = true
        return conn
    }

    private fun request(method: String, url: String,
                        contentType: String? = null,
                        body: ((OutputStream) -> Unit)? = null,
                        contentLength: Long = -1): String {
        val conn = open(method, url)
        try {
            if (body != null) {
                conn.doOutput = true
                if (contentType != null) {
                    conn.setRequestProperty("Content-Type", contentType)
                }
                if (contentLength >= 0) {
                    conn.setFixedLengthStreamingMode(contentLength)
                } else {
                    conn.setChunkedStreamingMode(64 * 1024)
                }
                conn.outputStream.use { out -> body(out) }
            }
            val code = conn.responseCode
            if (code !in 200..299) throw DriveException(code, errorBody(conn))
            return try {
                conn.inputStream.bufferedReader().use { it.readText() }
            } catch (e: Exception) {
                ""
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun errorBody(conn: HttpURLConnection): String = try {
        (conn.errorStream as InputStream?)?.bufferedReader()
            ?.use { it.readText().take(300) } ?: ""
    } catch (e: Exception) {
        ""
    }

    companion object {
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
    }
}
