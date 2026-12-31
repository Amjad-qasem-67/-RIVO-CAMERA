package com.rivocamera.app.camera

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Uses Gemini image editing. Original photo remains intact if the request fails. */
object GeminiPhotoEnhancer {
    fun enhance(context: Context, uri: Uri, apiKey: String, userPrompt: String): Boolean {
        if (apiKey.isBlank()) return false
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return false
        val prompt = "Edit the supplied photograph. $userPrompt. Return the edited image only. Aim for a 4K UHD 3840x2160-class high-resolution result where supported; do not crop or change identity, objects, or composition unless requested."
        val part = JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", Base64.encodeToString(bytes, Base64.NO_WRAP)))
        val textPart = JSONObject().put("text", prompt)
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(textPart).put(part))))
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("IMAGE")))
        val connection = (URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-image:generateContent?key=$apiKey").openConnection() as HttpURLConnection)
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 30000
            connection.readTimeout = 120000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode !in 200..299) return false
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val candidates = JSONObject(response).optJSONArray("candidates") ?: return false
            val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return false
            var edited: ByteArray? = null
            for (i in 0 until parts.length()) {
                val item = parts.optJSONObject(i)
                val imagePart = item?.optJSONObject("inline_data") ?: item?.optJSONObject("inlineData")
                val data = imagePart?.optString("data")
                if (!data.isNullOrBlank()) { edited = Base64.decode(data, Base64.DEFAULT); break }
            }
            val output = edited ?: return false
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(output) } ?: return false
            true
        } catch (_: Exception) { false } finally { connection.disconnect() }
    }
}
