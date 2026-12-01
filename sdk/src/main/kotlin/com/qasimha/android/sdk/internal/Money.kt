package com.qasimha.android.sdk.internal

internal object MoneyFormat {
    fun format(value: Double): String {
        val halalas = Math.round(Math.abs(value) * 100)
        val whole = halalas / 100
        val frac = (halalas % 100).toInt()
        val digits = whole.toString()
        val grouped = StringBuilder()
        for (i in digits.indices) {
            if (i > 0 && (digits.length - i) % 3 == 0) grouped.append(',')
            grouped.append(digits[i])
        }
        val text = if (frac == 0) grouped.toString() else grouped.toString() + "." + frac.toString().padStart(2, '0')
        return if (value < 0) "-$text" else text
    }
}

internal object PromoCopy {
    private const val SUMMARY_AR = "قسّمها على {plan} بقيمة {money}"
    private const val SUMMARY_EN = "Split into {plan} of {money}"

    fun summary(lang: String, plan: String, money: String): String =
        (if (lang == "en") SUMMARY_EN else SUMMARY_AR).replace("{plan}", plan).replace("{money}", money)

    fun planPhrase(lang: String, n: Int, frequency: String): String {
        if (lang == "en") {
            val word = when (frequency) {
                "monthly" -> "monthly "
                "weekly" -> "weekly "
                "biweekly", "fortnightly" -> "fortnightly "
                else -> ""
            }
            return n.toString() + " " + word + (if (n == 1) "payment" else "payments")
        }
        val freq = when (frequency) {
            "monthly" -> if (n == 2) "شهريتين" else "شهرية"
            "weekly" -> if (n == 2) "أسبوعيتين" else "أسبوعية"
            "biweekly", "fortnightly" -> "كل أسبوعين"
            else -> ""
        }
        val suffix = if (freq.isEmpty()) "" else " $freq"
        return when {
            n == 1 -> "دفعة واحدة$suffix"
            n == 2 -> "دفعتين$suffix"
            n <= 10 -> "$n دفعات$suffix"
            else -> "$n دفعة$suffix"
        }
    }
}

internal class PromoLine(
    val text: String,
    val symbolIndex: Int,
    val digits: String,
    val accessibleText: String,
)

internal object PromoText {
    const val LTR_ISOLATE: Char = '⁦'
    const val POP_ISOLATE: Char = '⁩'
    const val SYMBOL_PLACEHOLDER: Char = '￼'
    const val NO_BREAK_SPACE: Char = ' '

    fun compose(lang: String, plan: Plan): PromoLine {
        val digits = MoneyFormat.format(plan.instalmentAmount)
        val money = "" + LTR_ISOLATE + SYMBOL_PLACEHOLDER + NO_BREAK_SPACE + digits + POP_ISOLATE
        val phrase = PromoCopy.planPhrase(lang, plan.instalments, plan.frequency)
        val text = PromoCopy.summary(lang, phrase, money)
        val accessible = PromoCopy.summary(lang, phrase, "SAR $digits")
        return PromoLine(text, text.indexOf(SYMBOL_PLACEHOLDER), digits, accessible)
    }
}
