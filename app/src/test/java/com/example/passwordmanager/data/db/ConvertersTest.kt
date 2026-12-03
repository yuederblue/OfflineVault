package com.example.passwordmanager.data.db

import com.example.passwordmanager.data.model.FieldType
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun `field type converter round-trip`() {
        val encoded = converters.fromFieldType(FieldType.URL)
        val decoded = converters.toFieldType(encoded)
        assertEquals(FieldType.URL, decoded)
    }
}
