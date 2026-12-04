package dz.ostoradz.app.data

import java.security.SecureRandom

/** Activation codes: 12 random characters (~60 bits) grouped as XXXX-XXXX-XXXX, so they cannot be guessed. */
object ActivationCodes {
    const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun newSuffix(rng: SecureRandom = SecureRandom()): String =
        (1..12).map { ALPHABET[rng.nextInt(ALPHABET.length)] }
            .chunked(4)
            .joinToString("-") { it.joinToString("") }
}
