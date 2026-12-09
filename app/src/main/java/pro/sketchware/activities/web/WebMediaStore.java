package pro.sketchware.activities.web;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

import pro.sketchware.utility.FileUtil;

/** Copies picked media into the project and renders the launcher icons of the generated APK. */
public class WebMediaStore {

    public static final int[] ICON_SIZES = {48, 72, 96, 144, 192};
    public static final String[] ICON_DENSITIES = {"mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"};

    public static String iconsDir(String scId) {
        return WebProjectConfig.mediaDir(scId) + File.separator + "icons";
    }

    public static String iconForDensity(String scId, String density) {
        return iconsDir(scId) + File.separator + "ic_launcher_" + density + ".png";
    }

    /** Copies an arbitrary picked file into the project's media folder. */
    public static String storeFromUri(Context context, String scId, Uri uri, String prefix) throws IOException {
        String name = prefix + "_" + System.currentTimeMillis() + guessExtension(context, uri);
        File dir = new File(WebProjectConfig.mediaDir(scId));
        FileUtil.makeDir(dir.getAbsolutePath());
        File target = new File(dir, name);
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             OutputStream output = new FileOutputStream(target)) {
            if (input == null) {
                throw new IOException("Cannot read the selected file");
            }
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
        }
        return target.getAbsolutePath();
    }

    public static String storeFromFile(String scId, File source, String prefix) throws IOException {
        if (source == null || !source.isFile()) {
            throw new IOException("File not found");
        }
        File dir = new File(WebProjectConfig.mediaDir(scId));
        FileUtil.makeDir(dir.getAbsolutePath());
        String extension = "";
        int dot = source.getName().lastIndexOf('.');
        if (dot > 0) {
            extension = source.getName().substring(dot).toLowerCase(Locale.ROOT);
        }
        File target = new File(dir, prefix + "_" + System.currentTimeMillis() + extension);
        FileUtil.copyFile(source.getAbsolutePath(), target.getAbsolutePath());
        return target.getAbsolutePath();
    }

    private static String guessExtension(Context context, Uri uri) {
        String name = uri.getLastPathSegment();
        if (name != null) {
            int dot = name.lastIndexOf('.');
            if (dot > 0) {
                return name.substring(dot).toLowerCase(Locale.ROOT);
            }
        }
        String type = context.getContentResolver().getType(uri);
        if (type == null) {
            return ".bin";
        }
        switch (type) {
            case "image/png":
                return ".png";
            case "image/jpeg":
                return ".jpg";
            case "image/webp":
                return ".webp";
            case "audio/mpeg":
                return ".mp3";
            case "audio/ogg":
                return ".ogg";
            case "audio/wav":
            case "audio/x-wav":
                return ".wav";
            case "audio/mp4":
                return ".m4a";
            case "video/mp4":
                return ".mp4";
            default:
                return ".bin";
        }
    }

    /**
     * Renders {@code ic_launcher_<density>.png} for every supported density, either from the
     * picked image or from a generated letter icon.
     */
    public static void generateIcons(String scId, WebAppSettings settings) throws IOException {
        File dir = new File(iconsDir(scId));
        FileUtil.makeDir(dir.getAbsolutePath());
        Bitmap source = null;
        String custom = settings.icon.storedPath;
        if (WebAppSettings.ICON_CUSTOM.equals(settings.icon.mode) && custom != null && !custom.isEmpty()) {
            source = decodeSampled(custom, 512);
        }
        for (int i = 0; i < ICON_SIZES.length; i++) {
            int size = ICON_SIZES[i];
            Bitmap output = source != null
                    ? Bitmap.createScaledBitmap(source, size, size, true)
                    : renderLetterIcon(size, settings.iconLetter(),
                    parseColor(settings.icon.backgroundColor, 0xFF1F6FEB),
                    parseColor(settings.icon.foregroundColor, Color.WHITE));
            File target = new File(dir, "ic_launcher_" + ICON_DENSITIES[i] + ".png");
            try (OutputStream stream = new FileOutputStream(target)) {
                output.compress(Bitmap.CompressFormat.PNG, 100, stream);
            }
            if (output != source) {
                output.recycle();
            }
        }
        if (source != null) {
            source.recycle();
        }
    }

    public static Bitmap renderLetterIcon(int size, String letter, int background, int foreground) {
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0, 0, size, size, background,
                blend(background, Color.BLACK, 0.25f), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, size, size, paint);
        paint.setShader(null);
        paint.setColor(foreground);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size * 0.52f);
        Rect bounds = new Rect();
        String text = letter == null || letter.isEmpty() ? "A" : letter.substring(0, 1);
        paint.getTextBounds(text, 0, text.length(), bounds);
        float baseline = size / 2f + bounds.height() / 2f - bounds.bottom;
        canvas.drawText(text, size / 2f, baseline, paint);
        return bitmap;
    }

    private static Bitmap decodeSampled(String path, int maxSize) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        int sample = 1;
        int largest = Math.max(options.outWidth, options.outHeight);
        while (largest / sample > maxSize * 2) {
            sample *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        Bitmap decoded = BitmapFactory.decodeFile(path, options);
        if (decoded == null) {
            return null;
        }
        return square(decoded);
    }

    /** Crops the bitmap to a centered square so launcher icons never look stretched. */
    public static Bitmap square(Bitmap source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int side = Math.min(width, height);
        int x = (width - side) / 2;
        int y = (height - side) / 2;
        Bitmap cropped = Bitmap.createBitmap(source, x, y, side, side);
        if (cropped != source) {
            source.recycle();
        }
        return cropped;
    }

    public static int parseColor(String raw, int fallback) {
        try {
            return Color.parseColor(raw);
        } catch (Exception e) {
            return fallback;
        }
    }

    public static int blend(int from, int to, float ratio) {
        float inverse = 1f - ratio;
        int r = (int) (Color.red(from) * inverse + Color.red(to) * ratio);
        int g = (int) (Color.green(from) * inverse + Color.green(to) * ratio);
        int b = (int) (Color.blue(from) * inverse + Color.blue(to) * ratio);
        return Color.rgb(r, g, b);
    }

    /** Draws the splash logo (or the letter icon) into the project's media folder. */
    public static void generateSplashLogo(String scId, WebAppSettings settings) throws IOException {
        File dir = new File(WebProjectConfig.mediaDir(scId));
        FileUtil.makeDir(dir.getAbsolutePath());
        String logoPath = settings.splash.storedLogo;
        File target = new File(dir, "splash_logo.png");
        if (logoPath != null && !logoPath.isEmpty() && new File(logoPath).isFile()) {
            Bitmap bitmap = decodeSampled(logoPath, 512);
            if (bitmap != null) {
                try (OutputStream stream = new FileOutputStream(target)) {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
                }
                bitmap.recycle();
                settings.splash.storedLogo = target.getAbsolutePath();
                return;
            }
        }
        Bitmap generated = renderLetterIcon(384, settings.iconLetter(),
                parseColor(settings.icon.backgroundColor, 0xFF1F6FEB),
                parseColor(settings.icon.foregroundColor, Color.WHITE));
        try (OutputStream stream = new FileOutputStream(target)) {
            generated.compress(Bitmap.CompressFormat.PNG, 100, stream);
        }
        generated.recycle();
        settings.splash.storedLogo = target.getAbsolutePath();
    }

    /** Small rounded preview used by the settings screen. */
    public static Bitmap previewIcon(WebAppSettings settings, int size) {
        if (WebAppSettings.ICON_CUSTOM.equals(settings.icon.mode)
                && settings.icon.storedPath != null && new File(settings.icon.storedPath).isFile()) {
            Bitmap bitmap = decodeSampled(settings.icon.storedPath, size);
            if (bitmap != null) {
                Bitmap scaled = Bitmap.createScaledBitmap(bitmap, size, size, true);
                bitmap.recycle();
                return rounded(scaled, size);
            }
        }
        return rounded(renderLetterIcon(size, settings.iconLetter(),
                parseColor(settings.icon.backgroundColor, 0xFF1F6FEB),
                parseColor(settings.icon.foregroundColor, Color.WHITE)), size);
    }

    private static Bitmap rounded(Bitmap source, int size) {
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF rect = new RectF(0, 0, size, size);
        float radius = size * 0.22f;
        paint.setShader(new android.graphics.BitmapShader(source,
                Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, paint);
        source.recycle();
        return output;
    }
}
