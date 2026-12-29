package com.example.soundguytoolkit

import com.google.android.material.textfield.TextInputLayout

/** Convierte el texto en número y acepta tanto coma como punto decimal. */
fun String.toDecimalOrNull(): Double? = trim().replace(',', '.').toDoubleOrNull()

/** Lee el campo y muestra en él el error, si lo hay. Un campo vacío devuelve null sin error. */
fun TextInputLayout.readDecimal(positive: Boolean = false): Double? {
    val text = editText?.text?.toString().orEmpty()
    val value = text.toDecimalOrNull()
    val message = when {
        text.isBlank() -> null
        value == null -> R.string.numero_no_valido
        positive && value <= 0 -> R.string.mayor_que_cero
        else -> null
    }
    error = message?.let(context::getString)
    return value.takeIf { message == null }
}
