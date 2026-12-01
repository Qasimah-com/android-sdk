package com.qasimha.android.sdk

import com.qasimha.android.sdk.internal.MoneyFormat
import com.qasimha.android.sdk.internal.Plan
import com.qasimha.android.sdk.internal.PromoCopy
import com.qasimha.android.sdk.internal.PromoText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromoTextTest {

    private fun plan(instalments: Int, amount: Double, frequency: String = "monthly") = Plan(
        instalments = instalments,
        frequency = frequency,
        instalmentAmount = amount,
        firstInstalmentAmount = amount,
        lastInstalmentAmount = amount,
        feesIncludingVat = 0.0,
        totalPayable = amount * instalments,
        shariaCompliant = true,
    )

    @Test
    fun moneyUsesLatinDigitsGroupingAndHalalasOnlyWhenNonZero() {
        assertEquals("1,200", MoneyFormat.format(1200.0))
        assertEquals("300.50", MoneyFormat.format(300.5))
        assertEquals("1,234,567.89", MoneyFormat.format(1234567.89))
        assertEquals("0.05", MoneyFormat.format(0.05))
        assertEquals("100", MoneyFormat.format(99.999))
        assertEquals("10.01", MoneyFormat.format(10.005))
        assertEquals("999", MoneyFormat.format(999.0))
        assertEquals("1,000", MoneyFormat.format(1000.0))
        assertEquals("-12.50", MoneyFormat.format(-12.5))
        assertEquals("0", MoneyFormat.format(0.0))
    }

    @Test
    fun symbolSitsLeftOfTheNumberInsideAnLtrIsolate() {
        for (lang in listOf("ar", "en")) {
            val line = PromoText.compose(lang, plan(4, 300.0))
            val i = line.symbolIndex
            assertTrue(lang, i > 0)
            assertEquals(PromoText.LTR_ISOLATE, line.text[i - 1])
            assertEquals(PromoText.SYMBOL_PLACEHOLDER, line.text[i])
            assertEquals(PromoText.NO_BREAK_SPACE, line.text[i + 1])
            val end = line.text.indexOf(PromoText.POP_ISOLATE, i)
            assertTrue(lang, end > i)
            assertEquals("300", line.text.substring(i + 2, end))
            assertEquals("300", line.digits)
            assertTrue(lang, line.text.indexOf('3') > i)
        }
    }

    @Test
    fun noCurrencyWordOrCodeIsEverRendered() {
        for (lang in listOf("ar", "en")) {
            val text = PromoText.compose(lang, plan(4, 1200.5)).text
            assertFalse(text.contains("ريال"))
            assertFalse(text.contains("SAR"))
            assertFalse(text.contains("SR"))
            assertFalse(text.contains('﷼'))
        }
    }

    @Test
    fun sentencesMirrorTheWebWidget() {
        val ar = PromoText.compose("ar", plan(4, 300.0))
        assertEquals("قسّمها على 4 دفعات شهرية بقيمة " + ar.text.substring(ar.symbolIndex - 1), ar.text)
        val en = PromoText.compose("en", plan(4, 300.0))
        assertEquals("Split into 4 monthly payments of " + en.text.substring(en.symbolIndex - 1), en.text)
        assertEquals("Split into 4 monthly payments of SAR 300", en.accessibleText)
    }

    @Test
    fun planPhrasesFollowArabicNumberRules() {
        assertEquals("دفعة واحدة شهرية", PromoCopy.planPhrase("ar", 1, "monthly"))
        assertEquals("دفعتين شهريتين", PromoCopy.planPhrase("ar", 2, "monthly"))
        assertEquals("4 دفعات شهرية", PromoCopy.planPhrase("ar", 4, "monthly"))
        assertEquals("12 دفعة شهرية", PromoCopy.planPhrase("ar", 12, "monthly"))
        assertEquals("3 دفعات أسبوعية", PromoCopy.planPhrase("ar", 3, "weekly"))
        assertEquals("4 دفعات كل أسبوعين", PromoCopy.planPhrase("ar", 4, "biweekly"))
        assertEquals("4 دفعات", PromoCopy.planPhrase("ar", 4, "other"))
        assertEquals("1 monthly payment", PromoCopy.planPhrase("en", 1, "monthly"))
        assertEquals("4 monthly payments", PromoCopy.planPhrase("en", 4, "monthly"))
        assertEquals("6 fortnightly payments", PromoCopy.planPhrase("en", 6, "fortnightly"))
        assertEquals("3 payments", PromoCopy.planPhrase("en", 3, "quarterly"))
    }
}
