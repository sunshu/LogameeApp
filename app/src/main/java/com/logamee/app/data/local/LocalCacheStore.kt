package com.logamee.app.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight two-tier (in-memory + disk) JSON cache for Stale-While-Revalidate loading.
 */
class LocalCacheStore(context: Context) {

    private val cacheDir = File(context.cacheDir, "api_json_cache").apply { mkdirs() }
    private val memoryCache = ConcurrentHashMap<String, String>()

    private fun fileFor(key: String): File {
        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".json"
        return File(cacheDir, safeName)
    }

    fun getMemory(key: String): String? = memoryCache[key]

    suspend fun get(key: String): String? {
        memoryCache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            val file = fileFor(key)
            if (file.exists()) {
                runCatching { file.readText() }.getOrNull()?.also {
                    memoryCache[key] = it
                }
            } else {
                null
            }
        }
    }

    suspend fun put(key: String, json: String) {
        memoryCache[key] = json
        withContext(Dispatchers.IO) {
            runCatching { fileFor(key).writeText(json) }
        }
    }

    suspend fun clearAll() {
        memoryCache.clear()
        withContext(Dispatchers.IO) {
            cacheDir.listFiles()?.forEach { it.delete() }
        }
    }

    suspend fun totalCacheBytes(rootCacheDir: File): Long = withContext(Dispatchers.IO) {
        fun dirSize(f: File): Long {
            if (!f.exists()) return 0L
            if (f.isFile) return f.length()
            return f.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        dirSize(rootCacheDir)
    }
}
