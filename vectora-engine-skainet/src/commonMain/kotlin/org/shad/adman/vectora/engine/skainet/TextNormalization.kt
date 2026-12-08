package org.shad.adman.vectora.engine.skainet

/**
 * Canonical decomposition (Unicode NFD) of [text], applied before tokenizing.
 *
 * Uncased BERT strips accents by decomposing a character and dropping its combining marks
 * ("ü" becomes "u" + U+0308, then "u"). SKaiNET's tokenizer decomposes on the JVM and on
 * Android, but on Kotlin/Native its `UnicodeNormalization` returns the text unchanged
 * (0.67.0), so on iOS the accents stayed and "Grüße aus München!" embedded to a vector with
 * cosine 0.43 against the reference. The iOS actual decomposes with Foundation; the other
 * actuals return [text], because the tokenizer already does the work there.
 *
 * Remove this when SKaiNET normalizes on Apple targets.
 */
internal expect fun canonicalDecomposition(text: String): String
