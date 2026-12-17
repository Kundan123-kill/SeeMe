package com.example.util

import java.security.SecureRandom

object InviteCodeGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generate(length: Int = 6): String {
        val sb = StringBuilder(length)
        repeat(length.coerceIn(6, 10)) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }

    fun normalize(raw: String): String =
        raw.uppercase().filter { it in 'A'..'Z' || it in '2'..'9' }.take(10)

    fun isValid(code: String): Boolean =
        code.length in 6..10 && code.all { it in 'A'..'Z' || it in '2'..'9' }
}
