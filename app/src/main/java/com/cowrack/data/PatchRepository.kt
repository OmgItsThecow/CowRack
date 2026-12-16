package com.cowrack.data

import android.content.Context
import android.net.Uri
import com.cowrack.model.RackPatch
import com.cowrack.model.SubRackTemplate
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class PatchRepository(private val context: Context) {
    companion object {
        val json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        private val compactJson = Json {
            prettyPrint = false
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        private const val PREFS_NAME = "cowrack_prefs"
        private const val KEY_ACTIVE_PATCH_JSON = "active_patch_json"
    }

    private val patchesDir: File
        get() = File(context.filesDir, "patches").apply { if (!exists()) mkdirs() }

    private val subRacksDir: File
        get() = File(context.filesDir, "subracks").apply { if (!exists()) mkdirs() }

    fun listUserPatches(): List<RackPatch> {
        val files = patchesDir.listFiles { _, name -> name.endsWith(".cowrack") || name.endsWith(".json") }
            ?: return emptyList()
        return files.mapNotNull { f ->
            runCatching { json.decodeFromString<RackPatch>(f.readText()) }.getOrNull()
        }.sortedByDescending { it.updatedAtMs }
    }

    fun saveUserPatch(patch: RackPatch): RackPatch {
        val stamped = patch.copy(updatedAtMs = System.currentTimeMillis())
        val safeName = stamped.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
        File(patchesDir, "$safeName.cowrack").writeText(json.encodeToString(stamped))
        return stamped
    }

    fun deleteUserPatch(patchId: String) {
        val safeName = patchId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        File(patchesDir, "$safeName.cowrack").delete()
    }

    fun listSubRacks(): List<SubRackTemplate> {
        val files = subRacksDir.listFiles { _, name -> name.endsWith(".cowsub") || name.endsWith(".json") }
            ?: return emptyList()
        return files.mapNotNull { f ->
            runCatching { json.decodeFromString<SubRackTemplate>(f.readText()) }.getOrNull()
        }.sortedByDescending { it.createdAtMs }
    }

    fun saveSubRack(template: SubRackTemplate): SubRackTemplate {
        val stamped = template.copy(createdAtMs = System.currentTimeMillis())
        val safeName = stamped.id.replace(Regex("[^A-Za-z0-9_-]"), "_")
        File(subRacksDir, "$safeName.cowsub").writeText(json.encodeToString(stamped))
        return stamped
    }

    fun deleteSubRack(templateId: String) {
        val safeName = templateId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        File(subRacksDir, "$safeName.cowsub").delete()
    }

    fun saveLastActivePatch(patch: RackPatch) {
        runCatching {
            val encoded = compactJson.encodeToString(patch)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ACTIVE_PATCH_JSON, encoded)
                .apply()
        }
    }

    fun loadLastActivePatch(): RackPatch? = runCatching {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_PATCH_JSON, null) ?: return null
        json.decodeFromString<RackPatch>(raw)
    }.getOrNull()

    fun exportPatchToUri(patch: RackPatch, uri: Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.encodeToString(patch).toByteArray(Charsets.UTF_8))
            out.flush()
        } ?: return false
        true
    }.getOrDefault(false)

    fun importPatchFromUri(uri: Uri): RackPatch? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { inp ->
            val raw = inp.bufferedReader(Charsets.UTF_8).readText()
            json.decodeFromString<RackPatch>(raw)
        }
    }.getOrNull()
}
