package com.screenless.desktop

import com.screenless.app.ui.Buzz
import com.screenless.app.ui.FeelDriver
import java.io.BufferedInputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.concurrent.thread

/** A tiny mixer. Java's own clips cannot change pitch, and the climbing notes need it. */
class DeskFeel : FeelDriver {
    private class Voice(val id: Int, val data: FloatArray, val step: Float, val volume: Float) { var at = 0f }

    private val sounds = HashMap<String, FloatArray?>()
    private val voices = ArrayList<Voice>()
    private val lock = Object()
    private var nextId = 1
    private var dead = false

    init {
        thread(isDaemon = true, name = "mixer") {
            try {
                mix()
            } catch (_: Exception) {
                // No sound card, or it was unplugged. The game reads fine without sound.
                dead = true
            }
        }
    }

    private fun load(name: String): FloatArray? = sounds.getOrPut(name) {
        try {
            val res = DeskFeel::class.java.getResourceAsStream("/raw/$name.wav") ?: return@getOrPut null
            AudioSystem.getAudioInputStream(BufferedInputStream(res)).use { ais ->
                val b = ais.readAllBytes()
                FloatArray(b.size / 2) { i -> ((b[i * 2].toInt() and 0xFF) or (b[i * 2 + 1].toInt() shl 8)).toShort() / 32768f }
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun play(name: String, rate: Float, volume: Float): Int {
        if (dead) return 0
        synchronized(lock) {
            val d = load(name) ?: return 0
            if (voices.size > 14) voices.removeAt(0)
            val id = nextId++
            voices.add(Voice(id, d, rate, volume * 0.55f))
            lock.notifyAll()
            return id
        }
    }

    override fun stop(handle: Int) {
        synchronized(lock) { voices.removeAll { it.id == handle } }
    }

    /** Laptops have nothing to buzz with. */
    override fun buzz(kind: Buzz, strength: Float) = Unit

    private fun mix() {
        val fmt = AudioFormat(RATE, 16, 1, true, false)
        val frames = 512
        val out = ByteArray(frames * 2)
        val sum = FloatArray(frames)
        var line: SourceDataLine? = null
        while (true) {
            synchronized(lock) {
                if (voices.isEmpty()) {
                    // Give the sound card back while there is nothing to play.
                    if (line != null) {
                        lock.wait(4_000)
                        if (voices.isEmpty()) {
                            line?.drain()
                            line?.close()
                            line = null
                        }
                    }
                    while (voices.isEmpty()) lock.wait()
                }
                sum.fill(0f)
                val it = voices.iterator()
                while (it.hasNext()) {
                    val v = it.next()
                    for (i in 0 until frames) {
                        val k = v.at.toInt()
                        if (k + 1 >= v.data.size) break
                        val f = v.at - k
                        sum[i] += (v.data[k] * (1f - f) + v.data[k + 1] * f) * v.volume
                        v.at += v.step
                    }
                    if (v.at.toInt() + 1 >= v.data.size) it.remove()
                }
            }
            for (i in 0 until frames) {
                val s = (sum[i].coerceIn(-1f, 1f) * 32767f).toInt()
                out[i * 2] = s.toByte()
                out[i * 2 + 1] = (s shr 8).toByte()
            }
            val l = line ?: AudioSystem.getSourceDataLine(fmt).also {
                it.open(fmt, frames * 2 * 4)
                it.start()
                line = it
            }
            l.write(out, 0, out.size)
        }
    }

    private companion object { const val RATE = 32000f }
}
