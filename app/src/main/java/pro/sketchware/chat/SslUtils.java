package pro.sketchware.chat;

import okhttp3.OkHttpClient;
import pro.sketchware.diagnostics.DiagnosticHttpInterceptor;

/**
 * Hardened TLS configuration for OkHttp clients.
 *
 * Replaces the previous trust-all TrustManager/HostnameVerifier: API keys and
 * workspace traffic now fail closed against invalid certificates instead of
 * being sent through any MITM proxy that presents a self-signed cert.
 *
 * The app's network security config trusts only system CAs, so a
 * user-installed proxy certificate cannot silently intercept API keys.
 * Cleartext remains allowed for LAN-hosted local AI servers and
 * self-hosted Supabase instances.
 */
public final class SslUtils {
    private SslUtils() {
    }

    /**
     * Returns a builder with validated TLS and no automatic redirects. A
     * cross-host redirect would otherwise forward provider headers such as
     * x-api-key to an unexpected host.
     */
    public static OkHttpClient.Builder hardenedClientBuilder() {
        return new OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor(new DiagnosticHttpInterceptor("API"));
    }

    /**
     * Compatibility alias for previous call sites of {@code relaxedClientBuilder}.
     * TLS is now validated; the name remains so call sites keep compiling.
     */
    @Deprecated
    public static OkHttpClient.Builder relaxedClientBuilder() {
        return hardenedClientBuilder();
    }
}
