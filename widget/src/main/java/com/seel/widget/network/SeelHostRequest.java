package com.seel.widget.network;

import androidx.annotation.NonNull;

/** One Seel call, as handed to the host's {@link SeelHostProvider}. */
public final class SeelHostRequest {

    private final SeelHostOperation operation;
    private final String path;
    private final String body;
    private final String apiVersion;

    /** Public so hosts can unit test their provider. */
    public SeelHostRequest(@NonNull SeelHostOperation operation, @NonNull String path,
                           @NonNull String body, @NonNull String apiVersion) {
        if (operation == null) throw new IllegalArgumentException("operation must not be null");
        if (path == null) throw new IllegalArgumentException("path must not be null");
        if (body == null) throw new IllegalArgumentException("body must not be null");
        if (apiVersion == null) throw new IllegalArgumentException("apiVersion must not be null");
        this.operation = operation;
        this.path = path;
        this.body = body;
        this.apiVersion = apiVersion;
    }

    @NonNull
    public SeelHostOperation getOperation() {
        return operation;
    }

    /** The Seel path with no host and path params filled, e.g. {@code /v1/ecommerce/quotes}. */
    @NonNull
    public String getPath() {
        return path;
    }

    /** The JSON body, to be POSTed to Seel unchanged. */
    @NonNull
    public String getBody() {
        return body;
    }

    /** The value to send as {@code X-Seel-Api-Version}. */
    @NonNull
    public String getApiVersion() {
        return apiVersion;
    }
}
