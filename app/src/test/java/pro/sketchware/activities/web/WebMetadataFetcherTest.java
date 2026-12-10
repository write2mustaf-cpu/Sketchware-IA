package pro.sketchware.activities.web;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WebMetadataFetcherTest {

    @Test
    public void extractTitleDecodesEntitiesAndCollapsesWhitespace() {
        assertEquals("Example & Site",
                WebMetadataFetcher.extractTitle("<html><head><title> Example &amp; Site </title></head>"));
        assertEquals("", WebMetadataFetcher.extractTitle("<html><head></head>"));
        assertEquals("", WebMetadataFetcher.extractTitle(null));
    }

    @Test
    public void extractIconResolvesRelativeLinks() {
        assertEquals("https://example.com/static/icon.png",
                WebMetadataFetcher.extractIcon(
                        "<link rel=\"icon\" href=\"/static/icon.png\">", "https://example.com/page"));
        assertEquals("https://cdn.example.com/icon.png",
                WebMetadataFetcher.extractIcon(
                        "<link rel=\"shortcut icon\" href=\"https://cdn.example.com/icon.png\">",
                        "https://example.com/page"));
    }

    @Test
    public void extractIconPrefersAppleTouchAndLargerSizes() {
        String html = "<link rel=\"icon\" href=\"/small.png\" sizes=\"32x32\">"
                + "<link rel=\"apple-touch-icon\" href=\"/touch.png\">"
                + "<link rel=\"icon\" href=\"/large.png\" sizes=\"192x192\">";
        assertEquals("https://example.com/touch.png",
                WebMetadataFetcher.extractIcon(html, "https://example.com/page"));
        assertEquals("https://example.com/large.png",
                WebMetadataFetcher.extractIcon(
                        "<link rel=\"icon\" href=\"/small.png\" sizes=\"32x32\">"
                                + "<link rel=\"icon\" href=\"/large.png\" sizes=\"192x192\">",
                        "https://example.com/page"));
    }

    @Test
    public void extractIconFallsBackToFavicon() {
        assertEquals("https://example.com/favicon.ico",
                WebMetadataFetcher.extractIcon("<html></html>", "https://example.com/page"));
        assertTrue(WebMetadataFetcher.extractIcon(
                "<link rel=\"icon\" href=\"data:image/png;base64,abc\">",
                "https://example.com/page").endsWith("/favicon.ico"));
    }

    @Test
    public void decodeEntitiesHandlesNumericReferences() {
        assertEquals("A B", WebMetadataFetcher.decodeEntities("A&#32;B"));
        assertEquals("é", WebMetadataFetcher.decodeEntities("&#233;"));
        assertEquals("😀", WebMetadataFetcher.decodeEntities("&#x1F600;"));
    }
}
