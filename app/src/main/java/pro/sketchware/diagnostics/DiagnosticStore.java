package pro.sketchware.diagnostics;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/** Durable, bounded, newest-first store for diagnostic entries. */
public final class DiagnosticStore {
    public static final int MAX_ENTRIES = 500;
    private static final String FILE_NAME = "diagnostic-log.json";
    private static volatile DiagnosticStore instance;

    private final File file;
    private final Object lock = new Object();
    private final List<DiagnosticEntry> entries = new ArrayList<>();
    private final ExecutorService writer = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "diagnostic-store");
        thread.setDaemon(true);
        return thread;
    });
    private boolean writeScheduled;

    public DiagnosticStore(File directory) {
        file = new File(directory, FILE_NAME);
        load();
    }

    public static DiagnosticStore getInstance(Context context) {
        DiagnosticStore local = instance;
        if (local == null) {
            synchronized (DiagnosticStore.class) {
                local = instance;
                if (local == null) {
                    File directory = new File(context.getApplicationContext().getFilesDir(), "diagnostics");
                    local = new DiagnosticStore(directory);
                    instance = local;
                }
            }
        }
        return local;
    }

    public void add(DiagnosticEntry entry) {
        addInternal(entry, false);
    }

    /** Used by the crash handler, where the process may die before an async write finishes. */
    public void addSync(DiagnosticEntry entry) {
        addInternal(entry, true);
    }

    private void addInternal(DiagnosticEntry entry, boolean sync) {
        if (entry == null) {
            return;
        }
        synchronized (lock) {
            entries.add(0, entry);
            while (entries.size() > MAX_ENTRIES) {
                entries.remove(entries.size() - 1);
            }
            if (sync) {
                persistLocked();
            } else {
                schedulePersistLocked();
            }
        }
    }

    public List<DiagnosticEntry> snapshot() {
        synchronized (lock) {
            return new ArrayList<>(entries);
        }
    }

    public int size() {
        synchronized (lock) {
            return entries.size();
        }
    }

    public boolean delete(String id) {
        if (id == null) {
            return false;
        }
        synchronized (lock) {
            for (int i = 0; i < entries.size(); i++) {
                if (id.equals(entries.get(i).getId())) {
                    entries.remove(i);
                    persistLocked();
                    return true;
                }
            }
        }
        return false;
    }

    public void clear() {
        synchronized (lock) {
            entries.clear();
            persistLocked();
        }
    }

    private void schedulePersistLocked() {
        if (writeScheduled) {
            return;
        }
        writeScheduled = true;
        try {
            writer.execute(() -> {
                synchronized (lock) {
                    writeScheduled = false;
                    persistLocked();
                }
            });
        } catch (RejectedExecutionException ignored) {
            writeScheduled = false;
        }
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        try {
            String json = readText(file);
            if (json.trim().isEmpty()) {
                return;
            }
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length() && entries.size() < MAX_ENTRIES; i++) {
                JSONObject object = array.optJSONObject(i);
                if (object != null) {
                    entries.add(DiagnosticEntry.fromJson(object));
                }
            }
        } catch (Exception ignored) {
            // A corrupt log must never prevent the app from starting.
        }
    }

    private void persistLocked() {
        JSONArray array = new JSONArray();
        try {
            for (DiagnosticEntry entry : entries) {
                array.put(entry.toJson());
            }
        } catch (Exception ignored) {
            return;
        }
        String json = array.toString();
        File directory = file.getParentFile();
        if (directory != null && !directory.exists() && !directory.mkdirs()) {
            return;
        }
        File temporary = new File(file.getPath() + ".tmp");
        try (FileOutputStream output = new FileOutputStream(temporary)) {
            output.write(json.getBytes(StandardCharsets.UTF_8));
            output.getFD().sync();
        } catch (IOException ignored) {
            return;
        }
        try {
            try {
                Files.move(temporary.toPath(), file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary.toPath(), file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception ignored) {
            copyFallback(temporary);
            //noinspection ResultOfMethodCallIgnored
            temporary.delete();
        }
    }

    private void copyFallback(File temporary) {
        try (FileInputStream input = new FileInputStream(temporary);
             FileOutputStream output = new FileOutputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
            output.getFD().sync();
        } catch (IOException ignored) {
        }
    }

    private static String readText(File file) throws IOException {
        try (InputStream input = new FileInputStream(file);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
            return output.toString(StandardCharsets.UTF_8.name());
        }
    }
}
