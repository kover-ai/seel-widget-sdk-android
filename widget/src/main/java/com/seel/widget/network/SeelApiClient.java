package com.seel.widget.network;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.seel.widget.core.Constants;
import com.seel.widget.core.SeelClient;
import com.seel.widget.core.SeelLogger;
import com.seel.widget.models.QuotesRequest;
import com.seel.widget.models.QuotesResponse;
import com.seel.widget.models.EventsRequest;
import com.seel.widget.models.EventsResponse;
import com.seel.widget.models.UserConfigRequest;

import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Seel API Client with improved error handling and retry mechanism
 * Thread-safe implementation with proper resource management
 */
public class SeelApiClient {
    
    private static final String TAG = Constants.TAG_API_CLIENT;
    private static volatile SeelApiClient instance;
    private static final ReentrantLock lock = new ReentrantLock();
    private static final String QUOTES_PATH = "/v1/ecommerce/quotes";
    private static final String EVENTS_PATH = "/v1/ecommerce/events";
    private static final String USER_CONFIG_PATH_PREFIX = "/v1/ecommerce/user-configs/";
    private static final SeelApiCallback<Void> IGNORE_RESULT = new SeelApiCallback<Void>() {
        @Override
        public void onSuccess(Void response) {}

        @Override
        public void onError(NetworkError error, String message) {}
    };
    
    private SeelApiService apiService;
    private SeelApiService logApiService;
    private Context context;
    private OkHttpClient okHttpClient;
    private OkHttpClient eventsHttpClient;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private boolean isInitialized = false;
    
    private SeelApiClient(@NonNull Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null");
        }
        this.context = context.getApplicationContext();
        initializeRetrofit(null);
    }
    
    /**
     * Get singleton instance with double-checked locking
     * @param context Application context
     * @return SeelApiClient instance
     */
    public static SeelApiClient getInstance(@NonNull Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null");
        }
        if (instance == null) {
            lock.lock();
            try {
                if (instance == null) {
                    instance = new SeelApiClient(context);
                }
            } finally {
                lock.unlock();
            }
        }
        return instance;
    }
    
    /**
     * Initialize Retrofit with improved error handling
     */
    private void initializeRetrofit(@Nullable String logBaseUrlOverride) {
        try {
            // Create logging interceptor with conditional logging
            HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor(message -> {
                if (SeelClient.getInstance().getEnvironment() == com.seel.widget.core.SeelEnvironment.DEVELOPMENT) {
                    Log.d(TAG, message);
                }
            });
            loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BODY);
            
            loggingInterceptor.redactHeader(Constants.API_KEY_HEADER);

            Interceptor authInterceptor = new Interceptor() {
                @Override
                public Response intercept(Chain chain) throws IOException {
                    Request originalRequest = chain.request();
                    
                    // Add authentication headers
                    Request.Builder requestBuilder = originalRequest.newBuilder()
                            .addHeader(Constants.CONTENT_TYPE_HEADER, Constants.JSON_CONTENT_TYPE)
                            .addHeader(Constants.ACCEPT_HEADER, Constants.JSON_CONTENT_TYPE)
                            .addHeader(Constants.API_VERSION_HEADER, Constants.VERSION);
                    
                    // Add API Key with validation
                    String apiKey = SeelClient.getInstance().getApiKey();
                    if (apiKey != null && !apiKey.trim().isEmpty()) {
                        requestBuilder.addHeader(Constants.API_KEY_HEADER, apiKey);
                    } else {
                        Log.w(TAG, "API key is missing or empty");
                    }
                    
                    Request newRequest = requestBuilder.build();
                    SeelLogger.debug(TAG, "Making request to: %s", newRequest.url());
                    
                    return chain.proceed(newRequest);
                }
            };

            OkHttpClient baseClient = new OkHttpClient.Builder()
                    .addInterceptor(authInterceptor)
                    // OkHttp replays a 503 that carries Retry-After: 0 on its own, which would bypass our
                    // attempt cap; hiding the header leaves retries to RetryInterceptor and the events client.
                    .addNetworkInterceptor(chain -> {
                        Response response = chain.proceed(chain.request());
                        return response.code() == 503
                                ? response.newBuilder().removeHeader("Retry-After").build()
                                : response;
                    })
                    .connectTimeout(Constants.REQUEST_TIMEOUT, TimeUnit.MILLISECONDS)
                    .readTimeout(Constants.READ_TIMEOUT, TimeUnit.MILLISECONDS)
                    .writeTimeout(Constants.WRITE_TIMEOUT, TimeUnit.MILLISECONDS)
                    .build();

            this.okHttpClient = baseClient.newBuilder()
                    .addInterceptor(new RetryInterceptor(Constants.MAX_RETRY_ATTEMPTS, Constants.RETRY_BASE_DELAY_MS))
                    .addInterceptor(loggingInterceptor)
                    // Caps retries plus backoff so a Seel outage cannot stall the cart.
                    .callTimeout(Constants.CALL_TIMEOUT, TimeUnit.MILLISECONDS)
                    .build();

            // No app-level retry interceptor, so a failed event is not replayed by us. OkHttp's own
            // recovery stays on so the first event after an idle keep-alive is not lost to a stale
            // pooled connection; every createEvents call carries a fresh event_id so the server can
            // drop the rare duplicate when OkHttp resends after a post-send IO failure.
            this.eventsHttpClient = baseClient.newBuilder()
                    .addInterceptor(loggingInterceptor)
                    .retryOnConnectionFailure(true)
                    .build();

            // Retrofit picks its callback thread from the runtime it detects; pin it so integrators
            // always get callbacks on main.
            Executor mainThread = MAIN_HANDLER::post;

            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(SeelClient.getInstance().getBaseURL() + "/")
                    .client(okHttpClient)
                    .callbackExecutor(mainThread)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
            Retrofit logRetrofit = new Retrofit.Builder()
                    .baseUrl((logBaseUrlOverride != null ? logBaseUrlOverride : SeelClient.getInstance().getLogBaseURL()) + "/")
                    .client(eventsHttpClient)
                    .callbackExecutor(mainThread)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
            
            apiService = retrofit.create(SeelApiService.class);
            logApiService = logRetrofit.create(SeelApiService.class);
            isInitialized = true;
            
            Log.i(TAG, "Retrofit initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize Retrofit", e);
            isInitialized = false;
        }
    }
    
    /**
     * Get quote with improved error handling
     * @param quote Quote request
     * @param callback API callback
     */
    public void getQuotes(@NonNull QuotesRequest quote, @NonNull SeelApiCallback<QuotesResponse> callback) {
        // Read once: a configure during this call's retries must not switch where they go.
        SeelHostProvider provider = SeelClient.getInstance().getHostProvider();
        // Provider mode never touches Retrofit, so a failed Retrofit init must not block it.
        if (provider == null && !isInitialized) {
            Log.e(TAG, Constants.ERROR_CLIENT_NOT_INITIALIZED);
            postError(callback, NetworkError.CONFIGURATION_ERROR, Constants.ERROR_CLIENT_NOT_INITIALIZED);
            return;
        }
        
        if (!SeelClient.getInstance().isConfigured()) {
            Log.e(TAG, Constants.ERROR_NOT_CONFIGURED);
            postError(callback, NetworkError.CONFIGURATION_ERROR, Constants.ERROR_NOT_CONFIGURED);
            return;
        }
        
        if (quote == null) {
            Log.e(TAG, Constants.ERROR_REQUEST_NULL);
            postError(callback, NetworkError.CONFIGURATION_ERROR, Constants.ERROR_REQUEST_NULL);
            return;
        }
        
        SeelLogger.debug(TAG, "Getting quotes for cart: %s", quote.getCartID());

        if (provider != null) {
            String json = serialiseOrFail(quote, callback);
            if (json == null) return;
            SeelHostRequest hostRequest = new SeelHostRequest(SeelHostOperation.QUOTE, QUOTES_PATH,
                    json, Constants.VERSION);
            HostProviderCall.start(provider, hostRequest, QuotesResponse.class,
                    Constants.MAX_RETRY_ATTEMPTS, callback);
            return;
        }
        
        Call<QuotesResponse> call = apiService.getQuotes(quote);
        call.enqueue(new Callback<QuotesResponse>() {
            @Override
            public void onResponse(Call<QuotesResponse> call, retrofit2.Response<QuotesResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    SeelLogger.debug(TAG, "Quote request successful");
                    callback.onSuccess(response.body());
                } else {
                    String publicMsg = "Server error: " + response.code();
                    if (response.errorBody() != null) {
                        try {
                            String body = response.errorBody().string();
                            SeelLogger.debug(TAG, "Quote error body: %s", body);
                        } catch (IOException e) {
                            SeelLogger.debug(TAG, "Failed to read error body");
                        }
                    }
                    callback.onError(NetworkError.SERVER_ERROR, publicMsg);
                }
            }
            
            @Override
            public void onFailure(Call<QuotesResponse> call, Throwable t) {
                SeelLogger.debug(TAG, "Quote request failed: %s", t != null ? t.getMessage() : "unknown");
                callback.onError(NetworkError.NETWORK_ERROR, "Network request failed");
            }
        });
    }
    
    /**
     * Create event with improved error handling
     * @param eventsRequest Event request
     * @param callback API callback
     */
    public void createEvents(@NonNull EventsRequest eventsRequest, @NonNull SeelApiCallback<EventsResponse> callback) {
        SeelHostProvider provider = SeelClient.getInstance().getHostProvider();
        if (provider == null && !isInitialized) {
            Log.e(TAG, Constants.ERROR_CLIENT_NOT_INITIALIZED);
            postError(callback, NetworkError.CONFIGURATION_ERROR, Constants.ERROR_CLIENT_NOT_INITIALIZED);
            return;
        }
        
        if (!SeelClient.getInstance().isConfigured()) {
            Log.e(TAG, Constants.ERROR_NOT_CONFIGURED);
            postError(callback, NetworkError.CONFIGURATION_ERROR, Constants.ERROR_NOT_CONFIGURED);
            return;
        }
        
        if (eventsRequest == null) {
            Log.e(TAG, Constants.ERROR_REQUEST_NULL);
            postError(callback, NetworkError.CONFIGURATION_ERROR, Constants.ERROR_REQUEST_NULL);
            return;
        }
        
        // Direct callers skip SeelWidgetSDK; the id is what lets the server drop an OkHttp resend.
        if (eventsRequest.getEventID() == null || eventsRequest.getEventID().isEmpty()) {
            eventsRequest.setEventID(java.util.UUID.randomUUID().toString());
        }

        SeelLogger.debug(TAG, "Creating events");

        if (provider != null) {
            String json = serialiseOrFail(eventsRequest, callback);
            if (json == null) return;
            SeelHostRequest hostRequest = new SeelHostRequest(SeelHostOperation.EVENT, EVENTS_PATH,
                    json, Constants.VERSION);
            // Events never retry: key-mode events have no app-level retry either.
            HostProviderCall.start(provider, hostRequest, EventsResponse.class, 1, callback);
            return;
        }

        Call<EventsResponse> call = logApiService.createEvents(eventsRequest);
        call.enqueue(new Callback<EventsResponse>() {
            @Override
            public void onResponse(Call<EventsResponse> call, retrofit2.Response<EventsResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    SeelLogger.debug(TAG, "Event creation successful");
                    callback.onSuccess(response.body());
                } else {
                    String publicMsg = "Server error: " + response.code();
                    if (response.errorBody() != null) {
                        try {
                            String body = response.errorBody().string();
                            SeelLogger.debug(TAG, "Event error body: %s", body);
                        } catch (IOException e) {
                            SeelLogger.debug(TAG, "Failed to read event error body");
                        }
                    }
                    callback.onError(NetworkError.SERVER_ERROR, publicMsg);
                }
            }
            
            @Override
            public void onFailure(Call<EventsResponse> call, Throwable t) {
                SeelLogger.debug(TAG, "Event creation failed: %s", t != null ? t.getMessage() : "unknown");
                callback.onError(NetworkError.NETWORK_ERROR, "Network request failed");
            }
        });
    }
    
    /**
     * Post user config (opt-out). Fire-and-forget: logs result in non-production only.
     * @param userID   Customer user ID (path parameter)
     * @param request  UserConfigRequest body
     */
    public void postUserConfig(@NonNull String userID, @NonNull UserConfigRequest request) {
        SeelHostProvider provider = SeelClient.getInstance().getHostProvider();
        if ((provider == null && !isInitialized) || !SeelClient.getInstance().isConfigured()) {
            SeelLogger.debug(TAG, "postUserConfig skipped => client not ready");
            return;
        }

        if (provider != null) {
            // Retrofit rejects these @Path values, and unreserved encoding would leave a traversal segment.
            if (".".equals(userID) || "..".equals(userID)) {
                SeelLogger.debug(TAG, "postUserConfig skipped => invalid user id");
                postError(IGNORE_RESULT, NetworkError.NETWORK_ERROR, "Network request failed");
                return;
            }
            String json = serialiseOrFail(request, IGNORE_RESULT);
            if (json == null) return;
            SeelHostRequest hostRequest = new SeelHostRequest(SeelHostOperation.USER_CONFIG,
                    USER_CONFIG_PATH_PREFIX + encodePathSegment(userID), json, Constants.VERSION);
            HostProviderCall.start(provider, hostRequest, Void.class, Constants.MAX_RETRY_ATTEMPTS, IGNORE_RESULT);
            return;
        }

        Call<okhttp3.ResponseBody> call = apiService.postUserConfig(userID, request);
        call.enqueue(new Callback<okhttp3.ResponseBody>() {
            @Override
            public void onResponse(Call<okhttp3.ResponseBody> call, retrofit2.Response<okhttp3.ResponseBody> response) {
                if (SeelClient.getInstance().getEnvironment() != com.seel.widget.core.SeelEnvironment.PRODUCTION) {
                    if (response.isSuccessful()) {
                        try {
                            String body = response.body() != null ? response.body().string() : "(empty)";
                            SeelLogger.debug(TAG, "postUserConfig response => %s", body);
                        } catch (IOException e) {
                            SeelLogger.debug(TAG, "postUserConfig response => (read error)");
                        }
                    } else {
                        SeelLogger.debug(TAG, "postUserConfig failed => %d", response.code());
                    }
                }
            }

            @Override
            public void onFailure(Call<okhttp3.ResponseBody> call, Throwable t) {
                if (SeelClient.getInstance().getEnvironment() != com.seel.widget.core.SeelEnvironment.PRODUCTION) {
                    SeelLogger.debug(TAG, "postUserConfig failed => %s", t != null ? t.getMessage() : "unknown");
                }
            }
        });
    }

    // URLEncoder would turn a space into '+', which a path segment reads literally.
    @VisibleForTesting
    static String encodePathSegment(String value) {
        StringBuilder out = new StringBuilder();
        for (byte b : value.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
            int c = b & 0xFF;
            boolean unreserved = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '.' || c == '_' || c == '~';
            if (unreserved) {
                out.append((char) c);
            } else {
                out.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16)))
                        .append(Character.toUpperCase(Character.forDigit(c & 0xF, 16)));
            }
        }
        return out.toString();
    }

    // Key mode's Retrofit converter failures land in onFailure; match that instead of throwing to the caller.
    private static <T> String serialiseOrFail(Object body, SeelApiCallback<T> callback) {
        try {
            return HostProviderCall.toJson(body);
        } catch (Throwable t) {
            HostProviderCall.throwIfFatal(t);
            SeelLogger.debug(TAG, "Request serialisation failed: %s", t.getMessage());
            postError(callback, NetworkError.NETWORK_ERROR, "Network request failed");
            return null;
        }
    }

    private static <T> void postError(SeelApiCallback<T> callback, NetworkError error, String message) {
        MAIN_HANDLER.post(() -> callback.onError(error, message));
    }

    @VisibleForTesting
    OkHttpClient eventsHttpClient() {
        return eventsHttpClient;
    }

    /**
     * Check if client is initialized
     * @return true if initialized
     */
    public boolean isInitialized() {
        return isInitialized;
    }
    
    /**
     * Reinitialize client (useful when configuration changes)
     */
    public void reinitialize() {
        Log.i(TAG, "Reinitializing API client");
        initializeRetrofit(null);
    }

    /** Lets tests point the events client at a mock server without any static state. */
    @VisibleForTesting
    void reinitialize(@Nullable String logBaseUrl) {
        initializeRetrofit(logBaseUrl);
    }
    
    /**
     * API callback interface with improved error handling
     * @param <T> Response type
     */
    public interface SeelApiCallback<T> {
        /**
         * Called when request is successful
         * @param response Response object
         */
        void onSuccess(T response);
        
        /**
         * Called when request fails
         * @param error Network error type
         * @param message Error message
         */
        void onError(NetworkError error, String message);
    }
}





