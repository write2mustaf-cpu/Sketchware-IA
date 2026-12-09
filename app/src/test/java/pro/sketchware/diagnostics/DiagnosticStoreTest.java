package pro.sketchware.diagnostics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public final class DiagnosticStoreTest {
    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void persistsEntriesNewestFirst() throws Exception {
        File directory = temporary.newFolder("diagnostics");
        DiagnosticStore store = new DiagnosticStore(directory);
        store.addSync(entry("first", 1L));
        store.addSync(entry("second", 2L));
        store.addSync(entry("third", 3L));

        DiagnosticStore reloaded = new DiagnosticStore(directory);
        assertEquals(3, reloaded.size());
        assertEquals("third", reloaded.snapshot().get(0).getMessage());
        assertEquals("first", reloaded.snapshot().get(2).getMessage());
    }

    @Test
    public void keepsOnlyTheNewestEntries() {
        DiagnosticStore store = new DiagnosticStore(temporary.getRoot());
        for (int i = 0; i < DiagnosticStore.MAX_ENTRIES + 5; i++) {
            store.add(entry("entry-" + i, i + 1L));
        }
        store.addSync(entry("flush", 10_000L));
        assertEquals(DiagnosticStore.MAX_ENTRIES, store.size());
        assertEquals("flush", store.snapshot().get(0).getMessage());
        assertFalse(store.snapshot().stream()
                .anyMatch(entry -> entry.getMessage().equals("entry-0")));
    }

    @Test
    public void clearRemovesPersistedEntries() throws Exception {
        File directory = temporary.newFolder("diagnostics-clear");
        DiagnosticStore store = new DiagnosticStore(directory);
        store.addSync(entry("remove-me", 1L));
        store.clear();

        DiagnosticStore reloaded = new DiagnosticStore(directory);
        assertEquals(0, reloaded.size());
    }

    @Test
    public void corruptFileDoesNotPreventStartup() throws Exception {
        File directory = temporary.newFolder("diagnostics-corrupt");
        File file = new File(directory, "diagnostic-log.json");
        Files.write(file.toPath(), "{not-json".getBytes(StandardCharsets.UTF_8));

        DiagnosticStore store = new DiagnosticStore(directory);
        assertEquals(0, store.size());
        store.addSync(entry("recovered", 1L));
        assertEquals(1, new DiagnosticStore(directory).size());
    }

    @Test
    public void storesVersionAndRedactsMessage() {
        DiagnosticStore store = new DiagnosticStore(temporary.getRoot());
        DiagnosticEntry entry = DiagnosticEntry.builder()
                .level(DiagnosticEntry.LEVEL_ERROR)
                .category("Network")
                .message("request failed token=supersecret")
                .versionName("9.7.21 Preview")
                .versionCode(200)
                .build();
        store.addSync(entry);

        DiagnosticEntry saved = store.snapshot().get(0);
        assertEquals("9.7.21 Preview", saved.getVersionName());
        assertEquals(200, saved.getVersionCode());
        assertTrue(saved.getMessage().contains("token=***"));
        assertFalse(saved.getMessage().contains("supersecret"));
    }

    private static DiagnosticEntry entry(String message, long timestamp) {
        return DiagnosticEntry.builder()
                .message(message)
                .timestamp(timestamp)
                .build();
    }
}
