package com.nijatva.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The search box answers arithmetic and conversions; this pins down exactly what it answers. */
class MicroresultsTest {

    @Test
    fun `addition`() {
        assertEquals("4", Microresults.evaluate("2+2"))
        assertEquals("4", Microresults.evaluate("2 + 2"))
    }

    @Test
    fun `precedence beats left to right`() {
        assertEquals("14", Microresults.evaluate("2 + 3 * 4"))
        assertEquals("20", Microresults.evaluate("(2 + 3) * 4"))
    }

    @Test
    fun `division keeps its decimals`() {
        assertEquals("2.5", Microresults.evaluate("10/4"))
        assertEquals("0.333333", Microresults.evaluate("1/3"))
    }

    @Test
    fun `negative numbers and unary minus`() {
        assertEquals("-4", Microresults.evaluate("-2-2"))
        assertEquals("-6", Microresults.evaluate("-(2+4)"))
    }

    @Test
    fun `divide by zero is not an answer`() {
        assertNull(Microresults.evaluate("1/0"))
    }

    @Test
    fun `plain words are not arithmetic`() {
        assertNull(Microresults.evaluate("notes"))
        assertNull(Microresults.evaluate("123"))
        assertNull(Microresults.evaluate(""))
    }

    @Test
    fun `unbalanced brackets are refused`() {
        assertNull(Microresults.evaluate("(2+3"))
        assertNull(Microresults.evaluate("2+3)"))
    }

    @Test
    fun `length conversion`() {
        assertEquals("5 km = 3.106856 mi", Microresults.evaluate("5 km to mi"))
    }

    @Test
    fun `conversion words work too`() {
        assertEquals("5 km = 3.106856 mi", Microresults.evaluate("5 kilometres to miles"))
    }

    @Test
    fun `temperature uses offsets not factors`() {
        assertEquals("100 c = 212 f", Microresults.evaluate("100 c to f"))
        assertEquals("32 f = 0 c", Microresults.evaluate("32 f to c"))
    }

    @Test
    fun `mass conversion`() {
        assertEquals("30 kg = 66.138679 lb", Microresults.evaluate("30 kg to lb"))
    }

    @Test
    fun `unrelated units are refused`() {
        assertNull(Microresults.evaluate("5 km to kg"))
        assertNull(Microresults.evaluate("5 bananas to mi"))
    }

    @Test
    fun `same unit is not a conversion`() {
        assertNull(Microresults.evaluate("5 km to km"))
    }
}
