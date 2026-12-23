package com.screenless.app.engine

/**
 * Short codes that carry a result from one device to another with no internet at all.
 * A friend's code puts them on your board; a laptop's code hands its focus time to the phone.
 *
 * Letters that look alike are treated as the same (O is 0, I and L are 1), case and dashes don't matter,
 * and a check at the end catches typos. The codes are not secret and not cheat-proof: they are for friends.
 */
object Codes {
    private const val ABC = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private const val CHECK_BITS = 10

    private const val FRIEND_SALT = 0x155
    private const val DESK_SALT = 0x2AA
    private const val VERSION = 1

    const val NAME_MAX = 8

    data class Friend(
        val name: String,
        val avatar: Int,
        /** Low 4 bits of the week number, enough to tell this week from the ones around it. */
        val week: Int,
        val xp: Int,
        val flame: Int,
        val wins: Int,
    )

    /** One day on the laptop. [day] is the low 6 bits of the day number. */
    data class Desk(val day: Int, val focusMin: Int, val distractMin: Int, val slips: Int, val laptop: Int)

    // ---- bits ----

    private class Out {
        val bits = ArrayList<Boolean>()
        fun put(v: Int, n: Int) {
            val x = v.coerceIn(0, (1 shl n) - 1)
            for (i in n - 1 downTo 0) bits.add((x shr i) and 1 == 1)
        }
    }

    private class In(val bits: List<Boolean>) {
        var at = 0
        fun take(n: Int): Int {
            var v = 0
            repeat(n) { v = (v shl 1) or (if (bits[at++]) 1 else 0) }
            return v
        }
    }

    private fun check(bits: List<Boolean>, salt: Int): Int {
        var c = salt
        for (b in bits) {
            val top = ((c shr 9) and 1 == 1) != b
            c = (c shl 1) and 0x3FF
            if (top) c = c xor 0x233
        }
        return c
    }

    private fun seal(o: Out, salt: Int, group: Int): String {
        val c = check(o.bits, salt)
        o.put(c, CHECK_BITS)
        val s = o.bits.chunked(5).joinToString("") { five ->
            var v = 0
            for (i in 0 until 5) v = (v shl 1) or (if (five.getOrElse(i) { false }) 1 else 0)
            ABC[v].toString()
        }
        return s.chunked(group).joinToString("-")
    }

    private fun clean(text: String): String = text.uppercase().filter { it.isLetterOrDigit() }
        .replace('O', '0').replace('I', '1').replace('L', '1')

    private fun open(text: String, bits: Int, salt: Int): In? {
        val s = clean(text)
        if (s.length * 5 < bits + CHECK_BITS || s.length != (bits + CHECK_BITS + 4) / 5) return null
        val all = ArrayList<Boolean>()
        for (ch in s) {
            val v = ABC.indexOf(ch)
            if (v < 0) return null
            for (i in 4 downTo 0) all.add((v shr i) and 1 == 1)
        }
        val body = all.subList(0, bits)
        val sum = In(all.subList(bits, bits + CHECK_BITS)).take(CHECK_BITS)
        return if (sum == check(body, salt)) In(body) else null
    }

    // ---- friends ----

    private const val FRIEND_BITS = 3 + 4 + 4 + 11 + 7 + 8 + NAME_MAX * 5

    /** Keeps the letters A to Z of a name, which is all the code has room for. */
    fun shortName(name: String): String = name.uppercase().filter { it in 'A'..'Z' }.take(NAME_MAX).ifEmpty { "MOSSFAN" }

    fun friend(f: Friend): String {
        val o = Out()
        o.put(VERSION, 3)
        o.put(f.avatar, 4)
        o.put(f.week and 15, 4)
        o.put(f.xp / 10, 11)
        o.put(f.flame, 7)
        o.put(f.wins, 8)
        val n = shortName(f.name)
        for (i in 0 until NAME_MAX) o.put(if (i < n.length) n[i] - 'A' + 1 else 0, 5)
        return seal(o, FRIEND_SALT, 6)
    }

    /** Accepts a bare code or a whole pasted message with a code in it. */
    fun readFriend(text: String): Friend? {
        val found = Regex("[0-9A-Za-z]{6}-[0-9A-Za-z]{6}-[0-9A-Za-z]{6}").find(text)?.value ?: text
        val i = open(found, FRIEND_BITS, FRIEND_SALT) ?: return null
        if (i.take(3) != VERSION) return null
        val avatar = i.take(4)
        val week = i.take(4)
        val xp = i.take(11) * 10
        val flame = i.take(7)
        val wins = i.take(8)
        val name = buildString {
            repeat(NAME_MAX) {
                val v = i.take(5)
                if (v in 1..26) append('A' + (v - 1))
            }
        }
        if (name.isEmpty()) return null
        return Friend(name.lowercase().replaceFirstChar { it.uppercase() }, avatar, week, xp, flame, wins)
    }

    // ---- laptop ----

    private const val DESK_BITS = 6 + 10 + 10 + 4 + 5

    fun desk(d: Desk): String {
        val o = Out()
        o.put(d.day and 63, 6)
        o.put(d.focusMin, 10)
        o.put(d.distractMin, 10)
        o.put(d.slips, 4)
        o.put(d.laptop and 31, 5)
        return seal(o, DESK_SALT, 3)
    }

    fun readDesk(text: String): Desk? {
        val i = open(text, DESK_BITS, DESK_SALT) ?: return null
        return Desk(i.take(6), i.take(10), i.take(10), i.take(4), i.take(5))
    }
}
