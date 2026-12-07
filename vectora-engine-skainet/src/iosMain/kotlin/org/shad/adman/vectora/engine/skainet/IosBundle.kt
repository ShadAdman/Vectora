package org.shad.adman.vectora.engine.skainet

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile
import platform.posix.memcpy

/**
 * Loads model files from an app bundle. The engine itself is bundle-agnostic:
 * paths are relative to the bundle's resource directory, and the bundle is
 * passed explicitly (default: the main bundle).
 *
 * The counterpart of `AndroidAssets`; the default paths are the same.
 */
public object IosBundle {

    public suspend fun loadVocab(
        path: String = "minilm/vocab.txt",
        bundle: NSBundle = NSBundle.mainBundle,
    ): String = withContext(Dispatchers.IO) {
        readBytes(bundle, path).decodeToString()
    }

    public suspend fun loadSafeTensors(
        modelPath: String = "minilm/model.safetensors",
        configPath: String = "minilm/config.json",
        poolingConfigPath: String? = "minilm/pooling_config.json",
        bundle: NSBundle = NSBundle.mainBundle,
    ): ModelSource.SafeTensors = withContext(Dispatchers.IO) {
        ModelSource.SafeTensors(
            model = readBytes(bundle, modelPath),
            configJson = readBytes(bundle, configPath).decodeToString(),
            poolingConfigJson = poolingConfigPath?.let { readBytesOrNull(bundle, it)?.decodeToString() },
        )
    }

    public suspend fun loadGguf(
        modelPath: String,
        configPath: String,
        poolingConfigPath: String? = null,
        bundle: NSBundle = NSBundle.mainBundle,
    ): ModelSource.Gguf = withContext(Dispatchers.IO) {
        ModelSource.Gguf(
            model = readBytes(bundle, modelPath),
            configJson = readBytes(bundle, configPath).decodeToString(),
            poolingConfigJson = poolingConfigPath?.let { readBytesOrNull(bundle, it)?.decodeToString() },
        )
    }

    private fun readBytes(bundle: NSBundle, path: String): ByteArray =
        readBytesOrNull(bundle, path)
            ?: error("Model file not found in bundle ${bundle.bundlePath}: $path")

    @OptIn(ExperimentalForeignApi::class)
    private fun readBytesOrNull(bundle: NSBundle, path: String): ByteArray? {
        val root = bundle.resourcePath ?: return null
        val data = NSData.dataWithContentsOfFile("$root/$path") ?: return null
        val bytes = ByteArray(data.length.toInt())
        if (bytes.isNotEmpty()) {
            bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        }
        return bytes
    }
}
