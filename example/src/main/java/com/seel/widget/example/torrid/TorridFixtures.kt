package com.seel.widget.example.torrid

import com.google.gson.Gson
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

    fun quote(): QuotesResponse = Gson().fromJson(QUOTE_JSON, QuotesResponse::class.java)
}
