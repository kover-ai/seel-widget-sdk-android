package com.seel.widget.example;

import androidx.annotation.NonNull;

import com.seel.widget.network.SeelHostCallback;
import com.seel.widget.network.SeelHostProvider;
import com.seel.widget.network.SeelHostRequest;

/**
 * Answers every Seel call locally so the example runs with no backend and no API key.
 */
public class FakeHostProvider implements SeelHostProvider {

    private static final String QUOTE_JSON = "{"
            + "\"quote_id\":\"fake-quote-1\","
            + "\"status\":\"accepted\","
            + "\"type\":\"checkout\","
            + "\"is_default_on\":false,"
            + "\"currency\":\"USD\","
            + "\"price\":4.99,"
            + "\"extra_info\":{"
            + "\"widget_title\":\"Worry-Free Purchase\","
            + "\"display_widget_text\":[\"Covers lost, damaged or stolen packages.\"],"
            + "\"coverage_details_text\":[\"Free returns\",\"Fast refunds\"],"
            + "\"terms_url\":\"https://example.com/terms\","
            + "\"privacy_policy_url\":\"https://example.com/privacy\""
            + "}}";

    // SeelHostCallback may be answered on any thread, even inside send: the SDK hops to main itself.
    @Override
    public void send(@NonNull SeelHostRequest request, @NonNull SeelHostCallback callback) {
        switch (request.getOperation()) {
            case QUOTE:
                callback.onResponse(200, QUOTE_JSON);
                break;
            case EVENT:
                callback.onResponse(200, request.getBody());
                break;
            default:
                callback.onResponse(200, "{}");
                break;
        }
    }
}
