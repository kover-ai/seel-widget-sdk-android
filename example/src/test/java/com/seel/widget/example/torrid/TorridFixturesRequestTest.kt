package com.seel.widget.example.torrid

import com.google.gson.Gson
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// The test API rejects a quote request missing these fields, and Torrid engineers copy this fixture verbatim.
class TorridFixturesRequestTest {

    private val json: JsonObject = Gson().toJsonTree(TorridFixtures.request()).asJsonObject

    private fun assertHasKeys(obj: JsonObject, keys: List<String>) {
        val missing = keys.filterNot { obj.has(it) && !obj.get(it).isJsonNull }
        assertTrue("missing fields: $missing", missing.isEmpty())
    }

    @Test
    fun topLevelCarriesRequiredFields() {
        assertHasKeys(
            json,
            listOf(
                "type", "cart_id", "session_id", "merchant_id", "device_id", "device_category",
                "device_platform", "is_default_on", "line_items", "shipping_address", "customer",
            ),
        )
    }

    @Test
    fun lineItemCarriesRequiredFields() {
        val item = json.getAsJsonArray("line_items")[0].asJsonObject
        assertHasKeys(
            item,
            listOf(
                "line_item_id", "product_id", "variant_id", "product_title", "variant_title", "price", "quantity",
                "currency", "sales_tax", "requires_shipping", "final_price", "is_final_sale", "allocated_discounts",
                "condition", "category_1", "category_2", "image_urls", "shipping_origin",
            ),
        )
        assertEquals("US", item.getAsJsonObject("shipping_origin").get("country").asString)
    }

    @Test
    fun addressAndCustomerCarryRequiredFields() {
        assertHasKeys(
            json.getAsJsonObject("shipping_address"),
            listOf("address_1", "city", "state", "zipcode", "country"),
        )
        assertHasKeys(
            json.getAsJsonObject("customer"),
            listOf("customer_id", "first_name", "last_name", "email"),
        )
    }

    @Test
    fun priceStaysTheBagSubtotal() {
        val item = json.getAsJsonArray("line_items")[0].asJsonObject
        assertEquals(TorridFixtures.BAG_SUBTOTAL, item.get("price").asDouble, 0.0)
    }
}
