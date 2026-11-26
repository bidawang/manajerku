package com.example.manajerku.utils

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

class ThousandSeparatorVisualTransformation : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val originalText = text.text
        if (originalText.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val out = StringBuilder()
        val origToTrans = IntArray(originalText.length + 1)
        val transToOrig = mutableListOf<Int>()

        val len = originalText.length
        for (i in 0 until len) {
            origToTrans[i] = out.length
            transToOrig.add(i)

            out.append(originalText[i])

            val digitsRemaining = len - 1 - i
            if (digitsRemaining > 0 && digitsRemaining % 3 == 0) {
                out.append('.')
                transToOrig.add(i + 1)
            }
        }
        origToTrans[len] = out.length
        transToOrig.add(len)

        val transToOrigArray = transToOrig.toIntArray()

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, originalText.length)
                return origToTrans[clamped]
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, transToOrigArray.size - 1)
                return transToOrigArray[clamped]
            }
        }

        return TransformedText(AnnotatedString(out.toString()), offsetMapping)
    }
}
