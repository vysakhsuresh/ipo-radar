package com.layerbit.iporadar

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The person's PAN, kept only when they opt in ("Remember my PAN on this phone").
 *
 * Encrypted with AES-256-GCM under a key that lives in the Android Keystore and
 * never leaves it, stored in its own private preferences file. That file is not
 * in backup_rules.xml / data_extraction_rules.xml, so it is never backed up or
 * transferred (the key could not be restored anyway). This is what
 * EncryptedSharedPreferences does, without adding the (deprecated) library.
 *
 * The PAN never reaches the IPO Radar page: the page only learns whether one is
 * saved and its last four characters. It is typed into the registrar's own page,
 * inside the allotment-check view, by [AllotmentCheck].
 */
object PanVault {
    private const val FILE = "ipo-radar-pan"          // not in the backup rules on purpose
    private const val KEY_BLOB = "pan"
    private const val ALIAS = "ipo-radar-pan-key"
    private const val STORE = "AndroidKeyStore"
    private val PAN = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")

    fun valid(pan: String): Boolean = PAN.matches(pan)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(STORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    /** Saves [raw] (spaces dropped, upper-cased) when it is a well-formed PAN. */
    fun save(ctx: Context, raw: String): Boolean {
        val pan = raw.uppercase().filter { !it.isWhitespace() }
        if (!valid(pan)) return false
        return runCatching {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, key())
            val ct = c.doFinal(pan.toByteArray(Charsets.UTF_8))
            val blob = Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
            prefs(ctx).edit().putString(KEY_BLOB, blob).commit()
        }.getOrDefault(false)
    }

    /** The saved PAN, or null. A blob that no longer decrypts (key lost) is wiped. */
    fun load(ctx: Context): String? {
        val blob = prefs(ctx).getString(KEY_BLOB, null) ?: return null
        return runCatching {
            val (iv, ct) = blob.split(":", limit = 2).map { Base64.decode(it, Base64.NO_WRAP) }
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(c.doFinal(ct), Charsets.UTF_8).takeIf { valid(it) }
        }.getOrNull() ?: run { forget(ctx); null }
    }

    fun saved(ctx: Context): Boolean = prefs(ctx).contains(KEY_BLOB)

    /** "••••234F": enough for the person to recognise it, useless to anyone else. */
    fun hint(ctx: Context): String? = load(ctx)?.let { "••••" + it.takeLast(4) }

    fun forget(ctx: Context) {
        prefs(ctx).edit().clear().commit()
        runCatching { KeyStore.getInstance(STORE).apply { load(null) }.deleteEntry(ALIAS) }
    }
}
