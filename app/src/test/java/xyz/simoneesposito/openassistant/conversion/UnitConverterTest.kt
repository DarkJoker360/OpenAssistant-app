/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.conversion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UnitConverterTest {

    @Test
    fun `km to miles conversion`() {
        val result = UnitConverter.convert(10.0, "km", "miles")
        assertNotNull(result)
        assertEquals(6.21371, result!!.result, 0.001)
    }

    @Test
    fun `miles to km conversion`() {
        val result = UnitConverter.convert(10.0, "miles", "km")
        assertNotNull(result)
        assertEquals(16.0934, result!!.result, 0.001)
    }

    @Test
    fun `celsius to fahrenheit`() {
        val result = UnitConverter.convert(0.0, "celsius", "fahrenheit")
        assertNotNull(result)
        assertEquals(32.0, result!!.result, 0.001)
    }

    @Test
    fun `fahrenheit to celsius`() {
        val result = UnitConverter.convert(32.0, "fahrenheit", "celsius")
        assertNotNull(result)
        assertEquals(0.0, result!!.result, 0.001)
    }

    @Test
    fun `minus 40 celsius equals minus 40 fahrenheit`() {
        val result = UnitConverter.convert(-40.0, "celsius", "fahrenheit")
        assertNotNull(result)
        assertEquals(-40.0, result!!.result, 0.001)
    }

    @Test
    fun `kg to lbs conversion`() {
        val result = UnitConverter.convert(1.0, "kg", "lbs")
        assertNotNull(result)
        assertEquals(2.20462, result!!.result, 0.001)
    }

    @Test
    fun `liters to gallons conversion`() {
        val result = UnitConverter.convert(1.0, "liters", "gallons")
        assertNotNull(result)
        assertEquals(0.264172, result!!.result, 0.001)
    }

    @Test
    fun `alias normalization - kilometers to km`() {
        assertEquals("km", UnitConverter.normalize("kilometers"))
        assertEquals("km", UnitConverter.normalize("kilometre"))
        assertEquals("km", UnitConverter.normalize("Kilometers"))
    }

    @Test
    fun `alias normalization - pounds to lbs`() {
        assertEquals("lbs", UnitConverter.normalize("pounds"))
        assertEquals("lbs", UnitConverter.normalize("pound"))
        assertEquals("lbs", UnitConverter.normalize("lb"))
    }

    @Test
    fun `conversion with aliases works`() {
        val result = UnitConverter.convert(5.0, "kilometers", "miles")
        assertNotNull(result)
        assertEquals(3.107, result!!.result, 0.001)
    }

    @Test
    fun `unknown unit pair returns null`() {
        val result = UnitConverter.convert(1.0, "parsecs", "lightyears")
        assertNull(result)
    }

    @Test
    fun `meters to feet conversion`() {
        val result = UnitConverter.convert(1.0, "m", "feet")
        assertNotNull(result)
        assertEquals(3.28084, result!!.result, 0.001)
    }

    @Test
    fun `zero conversion returns zero`() {
        val result = UnitConverter.convert(0.0, "km", "miles")
        assertNotNull(result)
        assertEquals(0.0, result!!.result, 0.001)
    }
}
