package com.screenless.app.engine

/**
 * Reads an app's compiled code (a classes.dex file) just far enough to list the packages it is built from.
 * That tells the checker which kits are inside: a game engine, a banking security kit, a map, ad networks.
 *
 * Nothing here runs the app's code. It only reads names. Android-free, so it can be unit-tested.
 */
object DexReader {
    private const val MAX_TYPES = 70_000

    /** Dotted package names of every class the file declares, e.g. "com.unity3d.player". Empty if the bytes are not a dex file. */
    fun packages(dex: ByteArray): Set<String> {
        if (dex.size < 112) return emptySet()
        if (dex[0] != 'd'.code.toByte() || dex[1] != 'e'.code.toByte() || dex[2] != 'x'.code.toByte() || dex[3] != '\n'.code.toByte()) {
            return emptySet()
        }
        val stringCount = u32(dex, 56)
        val stringOff = u32(dex, 60)
        val typeCount = u32(dex, 64)
        val typeOff = u32(dex, 68)
        if (stringCount <= 0 || typeCount <= 0 || stringOff < 0 || typeOff < 0) return emptySet()
        if (typeOff.toLong() + typeCount.toLong() * 4 > dex.size) return emptySet()
        if (stringOff.toLong() + stringCount.toLong() * 4 > dex.size) return emptySet()

        val out = HashSet<String>()
        val n = minOf(typeCount, MAX_TYPES)
        for (i in 0 until n) {
            val strIdx = u32(dex, typeOff + i * 4)
            if (strIdx < 0 || strIdx >= stringCount) continue
            var p = u32(dex, stringOff + strIdx * 4)
            if (p < 0 || p >= dex.size) continue
            // Skip the length (a variable-size number), then read up to the terminating zero.
            while (p < dex.size && (dex[p].toInt() and 0x80) != 0) p++
            p++
            val start = p
            while (p < dex.size && dex[p].toInt() != 0) p++
            if (p - start < 4 || p - start > 300) continue
            val d = String(dex, start, p - start, Charsets.UTF_8)
            // A class descriptor looks like Lcom/example/Thing;  Arrays and primitives are skipped.
            if (d[0] != 'L') continue
            val slash = d.lastIndexOf('/')
            if (slash < 2) continue
            out.add(d.substring(1, slash).replace('/', '.'))
        }
        return out
    }

    /** True when any package in [found] is [sig] or sits inside it. */
    fun has(found: Set<String>, sig: String): Boolean {
        val inside = "$sig."
        return found.any { it == sig || it.startsWith(inside) }
    }

    private fun u32(b: ByteArray, o: Int): Int {
        if (o < 0 || o + 4 > b.size) return -1
        val v = (b[o].toLong() and 0xFF) or ((b[o + 1].toLong() and 0xFF) shl 8) or
            ((b[o + 2].toLong() and 0xFF) shl 16) or ((b[o + 3].toLong() and 0xFF) shl 24)
        return if (v > Int.MAX_VALUE) -1 else v.toInt()
    }
}
