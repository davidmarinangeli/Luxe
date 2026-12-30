package com.luxe.companion.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypedWeightTest {
    private fun type(keys: String) = keys.fold("", TypedWeight::press)

    @Test fun `types a weight with one decimal`() {
        assertEquals("36.4", type("36.4"))
        assertEquals("36.4", type("36.45"))
        assertEquals("0.5", type(".5"))
        assertEquals("250", type("2509"))
        assertEquals("3.6", type("3..6"))
        assertEquals("7", type("07"))
    }

    @Test fun `delete goes back one key`() {
        assertEquals("36.", type("36.4<"))
        assertEquals("", type("3<<"))
    }

    @Test fun `only a real weight can be saved`() {
        assertEquals(36.4, TypedWeight.grams("36.4")!!, 0.0)
        assertEquals(36.0, TypedWeight.grams("36.")!!, 0.0)
        assertNull(TypedWeight.grams(""))
        assertNull(TypedWeight.grams("0"))
        assertNull(TypedWeight.grams("0."))
    }
}
