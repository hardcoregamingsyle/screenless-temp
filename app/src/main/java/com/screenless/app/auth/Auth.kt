package com.screenless.app.auth

import android.content.Context
import com.screenless.app.data.Account
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Email accounts that live on this phone only. There is no server: the password is never stored,
 * only a salted PBKDF2 hash. Signing in on another phone is not possible yet, and that is said in the UI.
 */
object Auth {
    sealed class Result {
        data class Ok(val account: Account) : Result()
        /** [field] is the box to mark: "name", "email" or "password". */
        data class Err(val message: String, val field: String = "password") : Result()
    }

    @Serializable
    internal data class Rec(val email: String, val name: String, val salt: String, val hash: String, val at: Long)

    private const val PREFS = "screenless_auth"
    private const val KEY = "accounts"
    private const val ITERATIONS = 120_000
    private val json = Json { ignoreUnknownKeys = true }

    fun cleanEmail(raw: String): String = raw.trim().lowercase()

    fun validEmail(raw: String): Boolean {
        val e = cleanEmail(raw)
        if (e.length > 120) return false
        val at = e.indexOf('@')
        if (at <= 0 || at != e.lastIndexOf('@')) return false
        val domain = e.substring(at + 1)
        if (!domain.contains('.') || domain.startsWith('.') || domain.endsWith('.') || domain.contains("..")) return false
        return e.none { it.isWhitespace() || it == ',' || it == ';' }
    }

    /** Returns what is wrong with the password, or null when it is fine. */
    fun passwordProblem(p: String): String? = when {
        p.length < 8 -> "Use at least 8 characters."
        p.length > 100 -> "That's too long. Keep it under 100 characters."
        p.all { it.isDigit() } -> "Add a letter so it isn't just numbers."
        p.lowercase() in COMMON -> "That one is too common. Pick something harder to guess."
        else -> null
    }

    private val COMMON = setOf("password", "password1", "12345678", "123456789", "qwertyui", "iloveyou", "11111111", "abcd1234", "letmein1")

    internal fun hash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
    private fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)

    private fun load(ctx: Context): List<Rec> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return try {
            json.decodeFromString(ListSerializer(Rec.serializer()), raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(ctx: Context, list: List<Rec>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, json.encodeToString(ListSerializer(Rec.serializer()), list)).apply()
    }

    fun signUp(ctx: Context, name: String, email: String, password: String, now: Long = System.currentTimeMillis()): Result {
        val n = name.trim()
        val e = cleanEmail(email)
        if (n.length < 2) return Result.Err("Tell us what to call you (at least 2 letters).", "name")
        if (n.length > 30) return Result.Err("Keep your name under 30 characters.", "name")
        if (!validEmail(e)) return Result.Err("That email doesn't look right.", "email")
        passwordProblem(password)?.let { return Result.Err(it) }
        val all = load(ctx)
        if (all.any { it.email == e }) return Result.Err("There's already an account with that email. Try logging in.", "email")
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val rec = Rec(e, n, b64(salt), b64(hash(password, salt)), now)
        save(ctx, all + rec)
        return Result.Ok(Account(n, e, "email", now))
    }

    fun signIn(ctx: Context, email: String, password: String): Result {
        val e = cleanEmail(email)
        if (!validEmail(e)) return Result.Err("That email doesn't look right.", "email")
        if (password.isEmpty()) return Result.Err("Enter your password.")
        val rec = load(ctx).firstOrNull { it.email == e }
        // Same message for "no such account" and "wrong password", so it can't be used to find out who has an account.
        val wrong = Result.Err("Email or password is wrong.")
        if (rec == null) {
            hash(password, ByteArray(16)) // spend the same time either way
            return wrong
        }
        val ok = MessageDigest.isEqual(hash(password, unb64(rec.salt)), unb64(rec.hash))
        return if (ok) Result.Ok(Account(rec.name, rec.email, "email", rec.at)) else wrong
    }

    /** Pure check used by tests: does [password] match a stored salt and hash? */
    internal fun matches(password: String, saltB64: String, hashB64: String): Boolean =
        MessageDigest.isEqual(hash(password, unb64(saltB64)), unb64(hashB64))

    internal fun makeHash(password: String, salt: ByteArray): String = b64(hash(password, salt))
    internal fun makeSalt(salt: ByteArray): String = b64(salt)
}
