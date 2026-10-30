package com.footballiq.kids.core.theme

/** Persian digit formatting used across the whole UI. */
fun faDigits(value: Int): String = value.toString().map { ch ->
    when (ch) {
        '0' -> '۰'; '1' -> '۱'; '2' -> '۲'; '3' -> '۳'; '4' -> '۴'
        '5' -> '۵'; '6' -> '۶'; '7' -> '۷'; '8' -> '۸'; '9' -> '۹'
        else -> ch
    }
}.joinToString("")

fun faDigits(value: Float): String {
    val rounded = (value * 100).toInt()
    return faDigits(rounded) + "٪"
}

fun faPercent(rate: Float): String = faDigits((rate * 100).toInt()) + "٪"
