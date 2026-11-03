package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/** Agrupa los dígitos del teléfono para leerlo fácil; no cambia el valor. */
class PhoneNumberVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val sb = StringBuilder()
        val startIdx = if (digits.startsWith("+51")) {
            sb.append("+51 ")
            3
        } else if (digits.startsWith("+")) {
            sb.append("+")
            1
        } else 0

        var digitCount = 0
        for (i in startIdx until digits.length) {
            if (digitCount > 0 && digitCount % 3 == 0) sb.append(" ")
            sb.append(digits[i])
            digitCount++
        }

        val out = sb.toString()
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                var transformedOffset = offset
                if (digits.startsWith("+51") && offset > 3) transformedOffset += 1
                val digitsAfterPrefix = if (offset > startIdx) offset - startIdx else 0
                if (digitsAfterPrefix > 0) transformedOffset += (digitsAfterPrefix - 1) / 3
                return transformedOffset.coerceAtMost(out.length)
            }
            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 0) return 0
                var originalOffset = offset
                if (out.startsWith("+51 ")) {
                    if (offset > 4) originalOffset -= 1
                    else if (offset > 3) return 3
                }
                var spacesCount = 0
                for (i in 0 until offset.coerceAtMost(out.length)) {
                    if (out[i] == ' ') spacesCount++
                }
                originalOffset -= spacesCount
                return originalOffset.coerceAtMost(digits.length)
            }
        }
        return TransformedText(AnnotatedString(out), offsetMapping)
    }
}
