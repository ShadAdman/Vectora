package org.shad.adman.vectora.sample

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.shad.adman.vectora.engine.skainet.IosBundle
import org.shad.adman.vectora.engine.skainet.SkaiNetEmbeddingEngine
import org.shad.adman.vectora.engine.skainet.SkaiNetEngineConfig
import kotlin.math.sqrt
import kotlin.time.TimeSource

/** One reference sentence: cosine against the Python vector, and how long each embedding took. */
data class ReferenceResult(
    val text: String,
    val cosine: Float,
    val firstMillis: Double,
    val warmMillis: Double,
)

data class ReferenceReport(
    val results: List<ReferenceResult>,
    val lowestCosine: Float,
    val medianWarmMillis: Double,
)

data class SearchHit(val text: String, val score: Float)

@Serializable
private data class ReferenceCase(val text: String, val vector: List<Float>)

/**
 * What the sample app needs from the engine, in types Swift can use directly.
 * The model files come from the `minilm` folder of the main bundle ([IosBundle] defaults).
 */
class EmbeddingSession private constructor(
    private val engine: SkaiNetEmbeddingEngine,
    /** Time to read the model files and build the engine. */
    val loadMillis: Double,
) {
    val dimensions: Int get() = engine.dimensions

    private var indexed: List<Pair<String, FloatArray>> = emptyList()

    /**
     * Embeds every sentence of `minilm/embedding_reference.json` twice and compares it with the
     * Python sentence-transformers vector. The first pass includes warm-up; the second is "warm".
     */
    suspend fun checkReferences(): ReferenceReport {
        val cases = Json.decodeFromString<List<ReferenceCase>>(
            IosBundle.loadVocab(path = "minilm/embedding_reference.json"),
        )
        val first = cases.map { timed { engine.embed(it.text).values } }
        val warm = cases.map { timed { engine.embed(it.text).values } }
        val results = cases.indices.map { i ->
            ReferenceResult(
                text = cases[i].text,
                cosine = cosine(warm[i].first, cases[i].vector.toFloatArray()),
                firstMillis = first[i].second,
                warmMillis = warm[i].second,
            )
        }
        return ReferenceReport(
            results = results,
            lowestCosine = results.minOf { it.cosine },
            medianWarmMillis = results.map { it.warmMillis }.sorted().let { it[it.size / 2] },
        )
    }

    /** Embeds the documents that [search] ranks. Returns the time it took in milliseconds. */
    suspend fun index(texts: List<String>): Double {
        val (vectors, millis) = timed { engine.embed(texts) }
        indexed = texts.zip(vectors.map { it.values })
        return millis
    }

    suspend fun search(query: String, topK: Int): List<SearchHit> {
        val q = engine.embedQuery(query).values
        return indexed
            .map { (text, vector) -> SearchHit(text, cosine(q, vector)) }
            .sortedByDescending { it.score }
            .take(topK)
    }

    fun close() = engine.close()

    companion object {
        /** FP32 safetensors, `minilm/model.safetensors`. */
        suspend fun open(): EmbeddingSession {
            val (engine, millis) = timed {
                SkaiNetEmbeddingEngine.create(IosBundle.loadSafeTensors(), IosBundle.loadVocab())
            }
            return EmbeddingSession(engine, millis)
        }

        /**
         * Q8_0 GGUF, `minilm/model.q8_0.gguf`. With [keepPacked] the encoder weights stay in
         * 8-bit blocks; without it they are expanded to FP32 at load time.
         */
        suspend fun openQ8Gguf(keepPacked: Boolean): EmbeddingSession =
            openGguf("minilm/model.q8_0.gguf", SkaiNetEngineConfig(keepQuantizedWeightsPacked = keepPacked))

        /** FP16 GGUF, `minilm/model.f16.gguf`. */
        suspend fun openF16Gguf(): EmbeddingSession =
            openGguf("minilm/model.f16.gguf", SkaiNetEngineConfig())

        private suspend fun openGguf(modelPath: String, config: SkaiNetEngineConfig): EmbeddingSession {
            val (engine, millis) = timed {
                SkaiNetEmbeddingEngine.create(
                    IosBundle.loadGguf(
                        modelPath = modelPath,
                        configPath = "minilm/config.json",
                        poolingConfigPath = "minilm/pooling_config.json",
                    ),
                    IosBundle.loadVocab(),
                    config,
                )
            }
            return EmbeddingSession(engine, millis)
        }
    }
}

private inline fun <T> timed(block: () -> T): Pair<T, Double> {
    val mark = TimeSource.Monotonic.markNow()
    val value = block()
    return value to mark.elapsedNow().inWholeMicroseconds / 1000.0
}

private fun cosine(a: FloatArray, b: FloatArray): Float {
    var dot = 0f
    var na = 0f
    var nb = 0f
    for (i in a.indices) {
        dot += a[i] * b[i]
        na += a[i] * a[i]
        nb += b[i] * b[i]
    }
    return dot / (sqrt(na) * sqrt(nb))
}
