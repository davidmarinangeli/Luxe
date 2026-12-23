package com.luxe.companion.data.link

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECFieldFp
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * What keeps the relay blind: linkcrypto.ts on the web does the same, and both are held to linkvectors.json.
 * The reasoning is in docs/linked-phones.md.
 */
object LinkCrypto {
    private val rng = SecureRandom()
    fun random(n: Int) = ByteArray(n).also(rng::nextBytes)
    fun b64(b: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    fun unb64(t: String): ByteArray = Base64.getUrlDecoder().decode(t)

    fun mac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); doFinal(data) }

    /** HKDF-SHA256 (RFC 5869) without a salt. */
    fun hkdf(secret: ByteArray, info: ByteArray, length: Int = 32): ByteArray {
        val prk = mac(ByteArray(32), secret)
        var out = ByteArray(0)
        var t = ByteArray(0)
        var i = 1
        while (out.size < length) { t = mac(prk, t + info + byteArrayOf(i++.toByte())); out += t }
        return out.copyOf(length)
    }

    /** AES-256-GCM: iv (12) then text and tag, bound to [label] so a row cannot be passed off as another. */
    fun seal(key: ByteArray, label: String, plain: String, iv: ByteArray = random(12)): String =
        b64(iv + gcm(Cipher.ENCRYPT_MODE, key, iv, label).doFinal(plain.toByteArray()))

    fun open(key: ByteArray, label: String, sealed: String): String {
        val b = unb64(sealed)
        require(b.size > 28)
        return String(gcm(Cipher.DECRYPT_MODE, key, b.copyOf(12), label).doFinal(b, 12, b.size - 12))
    }

    private fun gcm(mode: Int, key: ByteArray, iv: ByteArray, label: String) = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        updateAAD(label.toByteArray())
    }

    /** The two keys a room's 32-byte secret gives: one for the text, one that turns a setting's name into a row id. */
    class RoomKeys(secret: ByteArray) {
        val text = hkdf(secret, "luxe-room-text".toByteArray())
        private val ids = hkdf(secret, "luxe-room-ids".toByteArray())
        fun rowId(name: String) = b64(mac(ids, name.toByteArray()).copyOf(16))
    }

    /** What the QR carries: version, room (16 bytes), secret (32), one-time invite (16). */
    fun packInvite(room: String, secret: ByteArray, invite: String) = b64(byteArrayOf(1) + unb64(room) + secret + unb64(invite))

    /* ----- the typed code: 8 characters prove both sides to each other over a fresh key exchange ----- */

    /** No 0/O, 1/I/L. */
    const val CODE_CHARS = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
    const val ROUNDS = 300_000
    fun newCode() = String(CharArray(8) { CODE_CHARS[rng.nextInt(CODE_CHARS.length)] })

    class Stretched(val key: ByteArray) { val slot = b64(mac(key, "slot".toByteArray()).copyOf(16)) }

    /** Slow on purpose: about a second on the dock's old processor, so guessing codes is not worth it. */
    fun stretch(code: String, rounds: Int = ROUNDS) = Stretched(
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(code.toCharArray(), "luxe-pair-v1".toByteArray(), rounds, 256)).encoded,
    )

    class Shared(val proof: String, val box: ByteArray)

    /** Both sides' keys: the exchange's secret and the stretched code, tied to the two public keys. */
    fun agree(exchange: ByteArray, code: ByteArray, dockPub: ByteArray, phonePub: ByteArray): Shared {
        val k = hkdf(exchange + code, "luxe-pair-v1".toByteArray() + dockPub + phonePub, 64)
        return Shared(b64(mac(k.copyOf(32), "phone".toByteArray())), k.copyOfRange(32, 64))
    }

    /** One offer's key pair (P-256), used for a single phone. */
    class Exchange {
        private val pair: KeyPair = KeyPairGenerator.getInstance("EC").run { initialize(ECGenParameterSpec("secp256r1")); generateKeyPair() }
        val pub: ByteArray = (pair.public as ECPublicKey).w.let { byteArrayOf(4) + fixed(it.affineX) + fixed(it.affineY) }

        fun with(theirs: ByteArray): ByteArray = KeyAgreement.getInstance("ECDH").run {
            init(pair.private); doPhase(point(theirs), true); generateSecret()
        }

        private fun fixed(n: BigInteger): ByteArray = n.toByteArray().let { b -> ByteArray(32).also { b.copyInto(it, maxOf(0, 32 - b.size), maxOf(0, b.size - 32)) } }
    }

    private val P256: ECParameterSpec by lazy {
        AlgorithmParameters.getInstance("EC").run { init(ECGenParameterSpec("secp256r1")); getParameterSpec(ECParameterSpec::class.java) }
    }

    /** A public key off the wire; one that is not on the curve is refused. */
    private fun point(raw: ByteArray): java.security.PublicKey {
        require(raw.size == 65 && raw[0] == 4.toByte())
        val x = BigInteger(1, raw.copyOfRange(1, 33))
        val y = BigInteger(1, raw.copyOfRange(33, 65))
        val p = (P256.curve.field as ECFieldFp).p
        require(x < p && y < p && (y * y - (x * x * x + P256.curve.a * x + P256.curve.b)).mod(p).signum() == 0)
        return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), P256))
    }
}
