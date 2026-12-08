package org.shad.adman.vectora.engine.skainet

import platform.Foundation.NSString
import platform.Foundation.decomposedStringWithCanonicalMapping

internal actual fun canonicalDecomposition(text: String): String {
    // ASCII has no decomposition; skip the bridge to NSString for the common case.
    if (text.all { it.code < 0x80 }) return text
    @Suppress("CAST_NEVER_SUCCEEDS")
    return (text as NSString).decomposedStringWithCanonicalMapping
}
