package org.shad.adman.vectora.engine.skainet

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import platform.Foundation.NSBundle
import platform.posix.getenv
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

@Serializable
private data class IosReferenceCase(val text: String, val vector: List<Float>)

/**
 * The iOS counterpart of the JVM `EmbeddingParityTest`: all-MiniLM-L6-v2 on the iOS simulator
 * against the same Python sentence-transformers reference vectors.
 *
 * A test binary has no app bundle, so the files come from two directories on the host, read
 * through [IosBundle] with a directory bundle (which is also what covers the loader):
 * - `VECTORA_MODEL_DIR`: `model.safetensors`, `config.json`, `pooling_config.json`
 * - `VECTORA_TEST_RESOURCES`: `vocab.txt`, `embedding_reference.json` (the JVM test resources)
 *
 * The Gradle build passes both to the simulator. Without them the tests print [SKIP_MARKER]
 * and return; when they run they print [RAN_MARKER], which CI checks for, so a silent skip
 * cannot pass as a green run.
 */
class IosEmbeddingParityTest {

    @OptIn(ExperimentalForeignApi::class)
    private fun env(name: String): String? = getenv(name)?.toKString()?.takeIf { it.isNotBlank() }

    private fun bundles(test: String): Pair<NSBundle, NSBundle>? {
        val modelDir = env("VECTORA_MODEL_DIR")
        val resourcesDir = env("VECTORA_TEST_RESOURCES")
        if (modelDir == null || resourcesDir == null) {
            println("$SKIP_MARKER $test: VECTORA_MODEL_DIR / VECTORA_TEST_RESOURCES not set")
            return null
        }
        val model = checkNotNull(NSBundle.bundleWithPath(modelDir)) { "not a directory: $modelDir" }
        val resources = checkNotNull(NSBundle.bundleWithPath(resourcesDir)) { "not a directory: $resourcesDir" }
        return model to resources
    }

    private suspend fun createEngine(model: NSBundle, resources: NSBundle): SkaiNetEmbeddingEngine =
        SkaiNetEmbeddingEngine.create(
            IosBundle.loadSafeTensors(
                modelPath = "model.safetensors",
                configPath = "config.json",
                poolingConfigPath = "pooling_config.json",
                bundle = model,
            ),
            IosBundle.loadVocab(path = "vocab.txt", bundle = resources),
        )

    @Test
    fun matchesPythonSentenceTransformers() = runTest(timeout = 10.minutes) {
        val (model, resources) = bundles("matchesPythonSentenceTransformers") ?: return@runTest
        val references = Json.decodeFromString<List<IosReferenceCase>>(
            IosBundle.loadVocab(path = "embedding_reference.json", bundle = resources),
        )
        assertTrue(references.isNotEmpty(), "no reference cases")
        val engine = createEngine(model, resources)
        var worst = 1f
        engine.use {
            assertEquals(384, engine.dimensions)
            for (case in references) {
                val actual = engine.embed(case.text).values
                assertEquals(case.vector.size, actual.size)
                val cos = cosine(actual, case.vector.toFloatArray())
                if (cos < worst) worst = cos
                assertTrue(cos >= 0.999f, "cosine $cos < 0.999 for: ${case.text}")
                val norm = sqrt(actual.sumOf { (it * it).toDouble() })
                assertTrue(abs(norm - 1.0) < 1e-3, "output not L2-normalized (|v|=$norm)")
            }
        }
        println("$RAN_MARKER matchesPythonSentenceTransformers: ${references.size} cases, lowest cosine $worst")
    }

    @Test
    fun twoEnginesCoexistAndCloseIndependently() = runTest(timeout = 10.minutes) {
        val (model, resources) = bundles("twoEnginesCoexistAndCloseIndependently") ?: return@runTest
        val first = createEngine(model, resources)
        val second = createEngine(model, resources)
        val before = second.embed("independent lifecycles").values
        first.close()
        val after = second.embed("independent lifecycles").values
        assertTrue(cosine(before, after) > 0.9999f)
        second.close()
        println("$RAN_MARKER twoEnginesCoexistAndCloseIndependently")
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

    private companion object {
        const val RAN_MARKER = "VECTORA_IOS_TEST_RAN"
        const val SKIP_MARKER = "VECTORA_IOS_TEST_SKIPPED"
    }
}
