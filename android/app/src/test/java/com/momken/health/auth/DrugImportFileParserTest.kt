package com.momken.health.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DrugImportFileParserTest {
    @Test fun parsesJsonProductsArray() {
        val products = DrugImportFileParser.parse("catalog.json", """{"products":[{"brand_name":"A"}]}""")
        assertEquals(1, products.length())
    }

    @Test fun parsesCsvWithIngredientsAndQuotedCommas() {
        val csv = "brand_name,generic_name,dosage_form,route,strength,strength_normalized,source_reference,ingredients,manufacturer\n" +
            "\"Brand, A\",Generic,tablet,oral,500 mg,500mg,https://example.org/a,\"Ingredient:500 mg\",Maker"
        val products = DrugImportFileParser.parse("catalog.csv", csv)
        assertEquals("Brand, A", products.getJSONObject(0).getString("brand_name"))
        assertEquals("500 mg", products.getJSONObject(0).getJSONArray("ingredients").getJSONObject(0).getString("amount"))
    }

    @Test fun rejectsCsvWithoutRequiredComposition() {
        assertThrows(IllegalArgumentException::class.java) {
            DrugImportFileParser.parse("catalog.csv", "brand_name,generic_name\nA,B")
        }
    }
}
