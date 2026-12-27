package com.sightline.app.ai

import android.os.Trace

internal inline fun <T> traceAnalysis(name: String, block: () -> T): T {
    Trace.beginSection(name)
    try {
        return block()
    } finally {
        Trace.endSection()
    }
}
