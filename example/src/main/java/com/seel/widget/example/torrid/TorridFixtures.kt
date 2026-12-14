package com.seel.widget.example.torrid

import com.google.gson.Gson
import com.seel.widget.models.QuotesRequest
import com.seel.widget.models.QuotesResponse

object TorridFixtures {

    const val BAG_SUBTOTAL = 211.87

    val QUOTE_JSON = """
        {"quote_id":"q_torrid_demo","type":"seel-wfp","price":1.98,"currency":"USD","status":"accepted",
         "extra_info":{"widget_title":"Worry-Free Purchase®",
          "widget_disclaimer":"Available only when all items ship to your home.",
          "display_widget_text":["Free returns\nTorrid's $6.00 return fee is waived.","30 extra days to return\n90-day return window, instead of the standard 60 days.","Shipping mishaps (lost, stolen, and damaged packages)\nCovers a refund or free reship."],
          "coverage_details_text":["Covers shipping mishaps (lost, stolen, and damaged packages), free returns, and extended return windows."]}}
    """.trimIndent()

    // Torrid's eligibility rule, so it is host copy rather than SDK copy.
    fun mixedCartReason(productName: String) = "$productName is only available when all items ship to your home."

    // The test API rejects a request without is_default_on or per-line allocated_discounts; keep this in step with the iOS fixture.
    fun request(): QuotesRequest = Gson().fromJson(
        """
        {"type":"seel-wfp","cart_id":"torrid-demo-cart","session_id":"torrid-demo-cart","merchant_id":"20251219208123118426",
         "device_id":"1737534673","device_category":"mobile","device_platform":"android","is_default_on":false,
         "line_items":[{"line_item_id":"1","product_id":"p1","variant_id":"v1","product_title":"Demo dress",
           "variant_title":"Demo dress","price":211.87,"quantity":1,"currency":"USD","sales_tax":0,
           "requires_shipping":true,"final_price":"211.87","is_final_sale":false,"allocated_discounts":0,
           "condition":"new","category_1":"Apparel","category_2":"Dresses","image_urls":[],
           "shipping_origin":{"country":"US"}}],
         "shipping_address":{"address_1":"7 Buswell Street","city":"Boston","state":"MA","zipcode":"02215","country":"US"},
         "customer":{"customer_id":"1111","first_name":"name","last_name":"name","email":"demo@example.com"}}
        """.trimIndent(),
        QuotesRequest::class.java,
    )

    fun quote(): QuotesResponse = Gson().fromJson(QUOTE_JSON, QuotesResponse::class.java)
}
