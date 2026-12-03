package com.seel.widget.models;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

/**
 * Guards the gson 2.8.5 to 2.13 jump: the 2.6.0 quote payload must parse the same way.
 */
public class QuotesResponseParsingTest {

    private static final String ACCEPTED_QUOTE = "{"
            + "\"quote_id\":\"q_123\",\"cart_id\":\"cart_1\",\"merchant_id\":\"m_1\","
            + "\"type\":\"ebth-wfp\",\"price\":2.99,\"sales_tax\":0.25,\"currency\":\"USD\","
            + "\"status\":\"accepted\",\"is_default_on\":true,\"created_ts\":\"2026-12-03T00:00:00Z\","
            + "\"line_items\":[{\"line_item_id\":\"li_1\",\"product_id\":\"p_1\",\"quantity\":2,\"price\":19.5,"
            + "\"currency\":\"USD\",\"requires_shipping\":true,\"is_final_sale\":false}],"
            + "\"coverages\":[{\"coverage_type\":\"wfp\",\"price\":2.99,\"extra_info\":{\"k\":1}}],"
            + "\"customer\":{\"customer_id\":\"c_1\",\"email\":\"a@b.c\"},"
            + "\"extra_info\":{\"terms_url\":\"https://seel.com/terms\",\"widget_title\":\"Worry-Free Purchase\","
            + "\"display_widget_text\":[\"line one\",\"line two\"],\"coverage_details_text\":[\"c1\"],"
            + "\"opt_out_warning_text\":\"sure?\",\"unknown_future_field\":42}"
            + "}";

    // leda fallback/common_channel/2.6.0/createQuote.json, what the server returns when quoting fails.
    private static final String LEDA_FALLBACK_QUOTE = "{"
            + "\"quote_id\":\"FB_QUOTE_ID\",\"session_id\":\"\",\"cart_id\":null,\"status\":\"rejected\","
            + "\"currency\":\"USD\",\"price\":0.0,\"created_ts\":\"\",\"merchant_id\":\"\",\"line_items\":null,"
            + "\"shipping_address\":{\"address_1\":\"\",\"address_2\":null,\"city\":\"\",\"state\":\"\",\"zipcode\":\"\",\"country\":\"\"},"
            + "\"customer\":{\"customer_id\":\"\",\"first_name\":\"\",\"last_name\":\"\",\"email\":\"\",\"phone\":\"\",\"extra_info\":null},"
            + "\"extra_info\":null}";

    @Test
    public void parsesAcceptedQuote() {
        QuotesResponse r = new Gson().fromJson(ACCEPTED_QUOTE, QuotesResponse.class);

        assertEquals("q_123", r.getQuoteID());
        assertEquals("ebth-wfp", r.getType());
        assertEquals(2.99, r.getPrice(), 0.0001);
        assertEquals(0.25, r.getSalesTax(), 0.0001);
        assertTrue(r.getIsDefaultOn());
        assertEquals(1, r.getLineItems().size());
        assertEquals(Integer.valueOf(2), r.getLineItems().get(0).getQuantity());
        assertEquals("wfp", r.getCoverages().get(0).getCoverageType());
        assertEquals("c_1", r.getCustomer().getCustomerID());
        assertEquals("https://seel.com/terms", r.getExtraInfo().getTermsURL());
        assertEquals(2, r.getExtraInfo().getDisplayWidgetText().size());
        assertEquals("sure?", r.getExtraInfo().getOptOutWarningText());
        assertFalse(r.isRejected());
    }

    @Test
    public void parsesLedaFallbackQuote() {
        QuotesResponse r = new Gson().fromJson(LEDA_FALLBACK_QUOTE, QuotesResponse.class);

        assertEquals("FB_QUOTE_ID", r.getQuoteID());
        assertTrue(r.isRejected());
        assertNull(r.getExtraInfo());
        assertNull(r.getLineItems());
    }
}
