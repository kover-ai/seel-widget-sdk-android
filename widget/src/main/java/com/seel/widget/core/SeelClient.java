package com.seel.widget.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.seel.widget.network.SeelHostProvider;


import java.util.concurrent.locks.ReentrantLock;

/**
 * SeelClient Singleton Class
 * Responsible for managing API configuration and network requests
 * Thread-safe implementation with proper error handling
 */
public class SeelClient {
    
    private static final String TAG = Constants.TAG_CLIENT;
    
    private static volatile SeelClient instance;
    private static final ReentrantLock lock = new ReentrantLock();
    
    private String apiKey;
    private SeelHostProvider hostProvider;
    private SeelEnvironment environment;
    private String baseURL;
    private Context context;
    private boolean isConfigured = false;
    
    private SeelClient() {
        this.environment = SeelEnvironment.PRODUCTION;
    }
    
    /**
     * Get singleton instance with double-checked locking
     */
    public static SeelClient getInstance() {
        if (instance == null) {
            lock.lock();
            try {
                if (instance == null) {
                    instance = new SeelClient();
                }
            } finally {
                lock.unlock();
            }
        }
        return instance;
    }
    
    /**
     * Configure SeelClient with validation
     * @param context Application context
     * @param apiKey API key
     * @param environment Environment (optional, defaults to production)
     * @param baseURL Custom base URL (optional)
     * @throws IllegalArgumentException if context or apiKey is null/empty
     * @deprecated Ship the Seel API key on your server instead of in the app: use
     * {@link #configure(Context, SeelHostProvider, SeelEnvironment)}.
     */
    @Deprecated
    public void configure(@NonNull Context context, @NonNull String apiKey, 
                         @Nullable SeelEnvironment environment, @Nullable String baseURL) {
        if (context == null) {
            throw new IllegalArgumentException(Constants.ERROR_CONTEXT_NULL);
        }
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalArgumentException(Constants.ERROR_API_KEY_NULL);
        }
        this.context = context.getApplicationContext();
        this.apiKey = apiKey.trim();
        this.hostProvider = null;
        this.environment = environment != null ? environment : SeelEnvironment.PRODUCTION;
        this.baseURL = baseURL;
        this.isConfigured = true;

        SeelLogger.setDebugEnabled(this.environment == SeelEnvironment.DEVELOPMENT);
        SeelLogger.info(TAG, "SeelClient configured for environment: %s", this.environment);
        
        // Save configuration to SharedPreferences
        saveConfiguration();
    }
    
    /**
     * Configure SeelClient (using default environment)
     * @param context Application context
     * @param apiKey API key
     * @throws IllegalArgumentException if context or apiKey is null/empty
     * @deprecated Ship the Seel API key on your server instead of in the app: use
     * {@link #configure(Context, SeelHostProvider, SeelEnvironment)}.
     */
    @Deprecated
    public void configure(@NonNull Context context, @NonNull String apiKey) {
        configure(context, apiKey, SeelEnvironment.PRODUCTION, null);
    }
    
    /**
     * Configure SeelClient to send every Seel call through the host's backend. Clears any stored
     * API key; the last configure call wins.
     * @param context Application context
     * @param hostProvider the host's forwarder to Seel
     * @param environment Environment (optional, defaults to production); drives debug logging only
     * @throws IllegalArgumentException if context or hostProvider is null
     */
    public void configure(@NonNull Context context, @NonNull SeelHostProvider hostProvider,
                          @Nullable SeelEnvironment environment) {
        if (context == null) {
            throw new IllegalArgumentException(Constants.ERROR_CONTEXT_NULL);
        }
        if (hostProvider == null) {
            throw new IllegalArgumentException(Constants.ERROR_HOST_PROVIDER_NULL);
        }
        this.context = context.getApplicationContext();
        this.hostProvider = hostProvider;
        this.apiKey = null;
        this.environment = environment != null ? environment : SeelEnvironment.PRODUCTION;
        this.baseURL = null;
        this.isConfigured = true;

        SeelLogger.setDebugEnabled(this.environment == SeelEnvironment.DEVELOPMENT);
        SeelLogger.info(TAG, "SeelClient configured with host provider for environment: %s", this.environment);

        saveConfiguration();
    }

    /**
     * Get the host provider
     * @return provider or null when configured with an API key or not configured
     */
    @Nullable
    public SeelHostProvider getHostProvider() {
        return hostProvider;
    }

    /**
     * Get current API Key
     * @return API key or null if not configured
     */
    @Nullable
    public String getApiKey() {
        return apiKey;
    }
    
    /**
     * Get current environment
     * @return current environment
     */
    @NonNull
    public SeelEnvironment getEnvironment() {
        return environment;
    }
    
    /**
     * Get current context
     * @return current context or null if not configured
     */
    @Nullable
    public Context getContext() {
        return context;
    }
    
    /**
     * Get base URL with validation
     * @return base URL for API requests
     */
    @NonNull
    public String getBaseURL() {
        if (baseURL != null && !baseURL.trim().isEmpty()) {
            return baseURL.trim();
        }
        
        switch (environment) {
            case DEVELOPMENT:
                return "https://api-test.seel.com";
            case PRODUCTION:
            default:
                return "https://api.seel.com";
        }
    }
    
    /**
     * Get log base URL for events
     * @return log domain per environment
     */
    @NonNull
    public String getLogBaseURL() {
        switch (environment) {
            case DEVELOPMENT:
                return "https://log-test.seel.com";
            case PRODUCTION:
            default:
                return "https://log.seel.com";
        }
    }
    
    /**
     * Check if configured properly
     * @return true if properly configured
     */
    public boolean isConfigured() {
        return isConfigured && context != null
                && (hostProvider != null || (apiKey != null && !apiKey.trim().isEmpty()));
    }
    
    /**
     * Build complete URL with validation
     * @param endpoint API endpoint
     * @return complete URL
     * @throws IllegalArgumentException if endpoint is null/empty
     */
    @NonNull
    public String buildURL(@NonNull String endpoint) {
        if (endpoint == null || endpoint.trim().isEmpty()) {
            throw new IllegalArgumentException(Constants.ERROR_ENDPOINT_NULL);
        }
        
        String base = getBaseURL();
        String cleanEndpoint = endpoint.trim();
        if (cleanEndpoint.startsWith("/")) {
            cleanEndpoint = cleanEndpoint.substring(1);
        }
        
        String url = base + "/" + cleanEndpoint;
        SeelLogger.debug(TAG, "Built URL: %s", url);
        return url;
    }
    
    /**
     * Persist the non-secret settings. The API key stays in memory: integrators call configure on
     * every process start, and a key in plain SharedPreferences is readable from backups and
     * rooted devices.
     */
    private void saveConfiguration() {
        if (context == null) {
            Log.w(TAG, "Cannot save configuration: context is null");
            return;
        }
        
        try {
            SharedPreferences prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = prefs.edit();
            editor.remove(Constants.KEY_API_KEY);
            editor.putString(Constants.KEY_ENVIRONMENT, environment.name());
            editor.putString(Constants.KEY_BASE_URL, baseURL);
            editor.apply();
            SeelLogger.debug(TAG, "Configuration saved successfully");
        } catch (Exception e) {
            SeelLogger.error(TAG, "Failed to save configuration", e);
        }
    }
    
    /**
     * Restore environment and base URL from SharedPreferences. The API key is never read from
     * disk; it comes only from configure in this process.
     * <p>Since the key moved to memory only, this no longer restores it: call
     * {@link #configure(Context, String, SeelEnvironment, String)} on every app start.
     * @param context Application context
     */
    public void loadConfiguration(@NonNull Context context) {
        if (context == null) {
            throw new IllegalArgumentException(Constants.ERROR_CONTEXT_NULL);
        }
        
        this.context = context.getApplicationContext();
        
        try {
            SharedPreferences prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
            if (prefs.contains(Constants.KEY_API_KEY)) {
                prefs.edit().remove(Constants.KEY_API_KEY).apply();
            }
            String envName = prefs.getString(Constants.KEY_ENVIRONMENT, SeelEnvironment.PRODUCTION.name());
            this.environment = SeelEnvironment.valueOf(envName);
            this.baseURL = prefs.getString(Constants.KEY_BASE_URL, null);
            this.isConfigured = isConfigured();
            
            SeelLogger.debug(TAG, "Configuration loaded: configured=%s", this.isConfigured);
        } catch (Exception e) {
            SeelLogger.error(TAG, "Failed to load configuration", e);
            this.isConfigured = false;
        }
    }
    
    /**
     * Reset configuration
     */
    public void reset() {
        this.apiKey = null;
        this.hostProvider = null;
        this.environment = SeelEnvironment.PRODUCTION;
        this.baseURL = null;
        this.isConfigured = false;
        SeelLogger.info(TAG, "Configuration reset");
    }
}

