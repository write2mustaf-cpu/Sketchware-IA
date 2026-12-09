package pro.sketchware.diagnostics;

import java.util.ArrayList;
import java.util.List;

/** One persisted diagnostic event. All user-facing strings are already redacted. */
public class DiagnosticEntry {
    public String id;
    public String sessionId;
    public long timestamp;
    public int level;
    public String section;
    public String screen;
    public String type;
    public String message;
    public String stackTrace;
    public String device;
    public String network;
    public String versionName;
    public int versionCode;
    public String buildType;
    public String fingerprint;
    public int count = 1;
    public List<String> breadcrumbs = new ArrayList<>();
}
