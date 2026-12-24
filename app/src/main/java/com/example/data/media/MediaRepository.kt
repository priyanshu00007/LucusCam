package com.example.data.media

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CapturedMediaItem
import com.example.data.model.ColorAdjustments
import com.example.data.model.CustomRecipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.lumenDataStore: DataStore<Preferences> by preferencesDataStore(name = "lumencam_prefs")

class MediaRepository(private val context: Context) {

    private object Keys {
        val LAST_GRID = stringPreferencesKey("last_grid")
        val LAST_RATIO = stringPreferencesKey("last_ratio")
        val HORIZON_ENABLED = booleanPreferencesKey("horizon_enabled")
        val HISTOGRAM_ENABLED = booleanPreferencesKey("histogram_enabled")
        val AUTO_ENHANCE = booleanPreferencesKey("auto_enhance")
        val RECIPES_JSON = stringPreferencesKey("custom_recipes_json")
        val TELEPROMPTER_SCRIPT = stringPreferencesKey("teleprompter_script")
    }

    val savedRecipesFlow: Flow<List<CustomRecipe>> = context.lumenDataStore.data.map { prefs ->
        decodeRecipes(prefs[Keys.RECIPES_JSON].orEmpty())
    }

    val teleprompterScriptFlow: Flow<String?> = context.lumenDataStore.data.map { prefs ->
        prefs[Keys.TELEPROMPTER_SCRIPT]
    }

    suspend fun saveRecipes(recipes: List<CustomRecipe>) {
        context.lumenDataStore.edit { prefs ->
            prefs[Keys.RECIPES_JSON] = encodeRecipes(recipes)
        }
    }

    suspend fun saveTeleprompterScript(script: String) {
        context.lumenDataStore.edit { prefs ->
            prefs[Keys.TELEPROMPTER_SCRIPT] = script
        }
    }

    suspend fun savePhotoBytes(
        bytes: ByteArray,
        extension: String,
        mimeType: String,
        width: Int,
        height: Int,
        filterUsed: String
    ): CapturedMediaItem? = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val name = "LUMEN_${stamp}.$extension"
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.WIDTH, width)
            put(MediaStore.Images.Media.HEIGHT, height)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LumenCam")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = context.contentResolver.insert(collection, values) ?: return@withContext null
        try {
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                context.contentResolver.update(uri, done, null, null)
            }
            val id = ContentUris.parseId(uri)
            CapturedMediaItem(
                id = id,
                uri = uri,
                displayName = name,
                isVideo = false,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                width = width,
                height = height,
                filterUsed = filterUsed
            )
        } catch (_: Exception) {
            try {
                context.contentResolver.delete(uri, null, null)
            } catch (_: Exception) {
            }
            null
        }
    }

    /**
     * Queries only LumenCam's own saved photos & videos from MediaStore (scoped storage compliant,
     * zero READ_MEDIA_* permissions required on Android 10+).
     */
    suspend fun loadCapturedMedia(): List<CapturedMediaItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<CapturedMediaItem>()
        // Photos
        try {
            val photoUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT
            )
            val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            } else {
                "${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?"
            }
            val args = arrayOf(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "%LumenCam%" else "LUMEN_%")
            context.contentResolver.query(
                photoUri, projection, selection, args,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val wCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    results += CapturedMediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(photoUri, id),
                        displayName = c.getString(nameCol) ?: "Lumen Photo",
                        isVideo = false,
                        dateAddedSec = c.getLong(dateCol),
                        width = c.getInt(wCol),
                        height = c.getInt(hCol)
                    )
                }
            }
        } catch (_: Exception) {
        }

        // Videos
        try {
            val videoUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.DURATION
            )
            val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
            } else {
                "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            }
            val args = arrayOf(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "%LumenCam%" else "LUMEN_%")
            context.contentResolver.query(
                videoUri, projection, selection, args,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    results += CapturedMediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(videoUri, id),
                        displayName = c.getString(nameCol) ?: "Lumen Video",
                        isVideo = true,
                        dateAddedSec = c.getLong(dateCol),
                        durationMs = c.getLong(durCol)
                    )
                }
            }
        } catch (_: Exception) {
        }

        results.sortedByDescending { it.dateAddedSec }
    }

    suspend fun deleteMedia(item: CapturedMediaItem): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.delete(item.uri, null, null) > 0
        } catch (_: Exception) {
            false
        }
    }

    fun shareMedia(uri: Uri, mimeType: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share via")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun encodeRecipes(list: List<CustomRecipe>): String {
        val arr = JSONArray()
        list.forEach { r ->
            val obj = JSONObject().apply {
                put("id", r.id)
                put("name", r.name)
                put("base", r.baseFilterId)
                put("int", r.filterIntensity.toDouble())
                put("exp", r.adjustments.exposure.toDouble())
                put("con", r.adjustments.contrast.toDouble())
                put("sat", r.adjustments.saturation.toDouble())
                put("wrm", r.adjustments.warmth.toDouble())
                put("tnt", r.adjustments.tint.toDouble())
                put("hl", r.adjustments.highlights.toDouble())
                put("sh", r.adjustments.shadows.toDouble())
                put("shp", r.adjustments.sharpness.toDouble())
                put("fd", r.adjustments.fade.toDouble())
                put("grn", r.adjustments.grain.toDouble())
                put("vig", r.adjustments.vignette.toDouble())
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodeRecipes(json: String): List<CustomRecipe> {
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        CustomRecipe(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            baseFilterId = o.getString("base"),
                            filterIntensity = o.optDouble("int", 1.0).toFloat(),
                            adjustments = ColorAdjustments(
                                exposure = o.optDouble("exp", 0.0).toFloat(),
                                contrast = o.optDouble("con", 0.0).toFloat(),
                                saturation = o.optDouble("sat", 0.0).toFloat(),
                                warmth = o.optDouble("wrm", 0.0).toFloat(),
                                tint = o.optDouble("tnt", 0.0).toFloat(),
                                highlights = o.optDouble("hl", 0.0).toFloat(),
                                shadows = o.optDouble("sh", 0.0).toFloat(),
                                sharpness = o.optDouble("shp", 0.0).toFloat(),
                                fade = o.optDouble("fd", 0.0).toFloat(),
                                grain = o.optDouble("grn", 0.0).toFloat(),
                                vignette = o.optDouble("vig", 0.0).toFloat()
                            )
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
