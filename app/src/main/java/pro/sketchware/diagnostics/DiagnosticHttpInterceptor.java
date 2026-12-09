package pro.sketchware.diagnostics;

import java.io.IOException;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/** Records API failures without reading or persisting request/response bodies. */
public final class DiagnosticHttpInterceptor implements Interceptor {
    private final String category;

    public DiagnosticHttpInterceptor() {
        this("Network");
    }

    public DiagnosticHttpInterceptor(String category) {
        this.category = category == null || category.trim().isEmpty() ? "Network" : category;
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        String endpoint = request.method() + " " + request.url().host() + request.url().encodedPath();
        DiagnosticLogger.breadcrumb("HTTP " + endpoint);
        try {
            Response response = chain.proceed(request);
            if (!response.isSuccessful()) {
                DiagnosticLogger.logWarning(category,
                        "HTTP " + response.code() + " for " + endpoint, null);
            }
            return response;
        } catch (IOException exception) {
            DiagnosticLogger.logError(category, "HTTP failed: " + endpoint, exception);
            throw exception;
        }
    }
}
