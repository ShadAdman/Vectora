package org.shad.adman.vectora.engine.skainet

/** SKaiNET's tokenizer decomposes with `java.text.Normalizer` on this target. */
internal actual fun canonicalDecomposition(text: String): String = text
