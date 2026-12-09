package mod.jbk.code;

import io.github.rosemoe.sora.lang.EmptyLanguage;
import io.github.rosemoe.sora.lang.Language;
import io.github.rosemoe.sora.langs.textmate.TextMateLanguage;
import io.github.rosemoe.sora.langs.textmate.registry.FileProviderRegistry;
import io.github.rosemoe.sora.langs.textmate.registry.GrammarRegistry;
import io.github.rosemoe.sora.langs.textmate.registry.provider.AssetsFileResolver;
import mod.jbk.util.LogUtil;
import pro.sketchware.SketchApplication;

public class CodeEditorLanguages {
    public static final String SCOPE_NAME_JAVA = "source.java";
    public static final String SCOPE_NAME_KOTLIN = "source.kotlin";
    public static final String SCOPE_NAME_XML = "text.xml";
    public static final String SCOPE_NAME_HTML = "text.html.basic";
    public static final String SCOPE_NAME_CSS = "source.css";
    public static final String SCOPE_NAME_JS = "source.js";
    public static final String SCOPE_NAME_JSON = "source.json";
    private static final String TAG = "CodeEditorLanguages";

    static {
        FileProviderRegistry.getInstance().addFileProvider(new AssetsFileResolver(SketchApplication.getContext().getAssets()));
        Throwable t;
        try {
            GrammarRegistry.getInstance().loadGrammars("textmate/languages.json");
        } catch (Exception e) {
            t = e;
            // fall-through
        } catch (NoSuchMethodError e) {
            t = e;
            LogUtil.e(TAG, "Probably running on a low API device");
            // fall-through
        }

    }

    /** Picks the TextMate grammar that matches a web file name, if one is bundled. */
    public static String scopeForFile(String fileName) {
        String name = fileName == null ? "" : fileName.toLowerCase(java.util.Locale.ROOT);
        int dot = name.lastIndexOf('.');
        String extension = dot > 0 ? name.substring(dot + 1) : "";
        switch (extension) {
            case "html":
            case "htm":
                return SCOPE_NAME_HTML;
            case "css":
                return SCOPE_NAME_CSS;
            case "js":
            case "mjs":
                return SCOPE_NAME_JS;
            case "json":
                return SCOPE_NAME_JSON;
            case "xml":
            case "svg":
                return SCOPE_NAME_XML;
            default:
                return null;
        }
    }

    public static Language loadTextMateLanguage(String scopeName) {
        Language language;

        try {
            language = TextMateLanguage.create(scopeName, true);
        } catch (Exception | NoSuchMethodError e) {
            LogUtil.e(TAG, "Failed to create language from scope name '" + scopeName + "', using empty one as default language", e);
            language = new EmptyLanguage();
        }

        return language;
    }
}
