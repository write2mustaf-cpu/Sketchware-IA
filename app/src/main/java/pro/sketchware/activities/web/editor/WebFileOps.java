package pro.sketchware.activities.web.editor;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import pro.sketchware.activities.web.WebProjectConfig;
import pro.sketchware.utility.FileUtil;

/** File system operations of the web code editor, all constrained to the project's www folder. */
public final class WebFileOps {

    public static final int SORT_NAME = 0;
    public static final int SORT_TYPE = 1;
    public static final int SORT_DATE = 2;

    public static class Node {
        public final String path;       // relative to www, "" for root
        public final String name;
        public final boolean directory;
        public final long size;
        public final long modified;
        public final int children;

        Node(String path, String name, boolean directory, long size, long modified, int children) {
            this.path = path;
            this.name = name;
            this.directory = directory;
            this.size = size;
            this.modified = modified;
            this.children = children;
        }
    }

    private WebFileOps() {
    }

    public static File root(String scId) {
        return new File(WebProjectConfig.wwwDir(scId));
    }

    public static File resolve(String scId, String relativePath) throws IOException {
        File root = root(scId);
        String normalized = relativePath == null ? "" : relativePath.replace('\\', '/').trim();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.contains("..")) {
            throw new IOException("Invalid path");
        }
        File target = normalized.isEmpty() ? root : new File(root, normalized);
        if (!target.getCanonicalPath().startsWith(root.getCanonicalPath())) {
            throw new IOException("Invalid path");
        }
        return target;
    }

    public static List<Node> list(String scId, String relativeDir, int sort) {
        List<Node> nodes = new ArrayList<>();
        File dir;
        try {
            dir = resolve(scId, relativeDir);
        } catch (IOException e) {
            return nodes;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return nodes;
        }
        String prefix = relativeDir == null || relativeDir.isEmpty() ? "" : relativeDir + "/";
        for (File child : children) {
            if (child.getName().startsWith(".")) {
                continue;
            }
            int count = 0;
            if (child.isDirectory()) {
                String[] grandChildren = child.list();
                count = grandChildren == null ? 0 : grandChildren.length;
            }
            nodes.add(new Node(prefix + child.getName(), child.getName(), child.isDirectory(),
                    child.length(), child.lastModified(), count));
        }
        switch (sort) {
            case SORT_TYPE:
                nodes.sort((a, b) -> {
                    if (a.directory != b.directory) {
                        return a.directory ? -1 : 1;
                    }
                    int byExtension = extension(a.name).compareTo(extension(b.name));
                    return byExtension != 0 ? byExtension : a.name.compareToIgnoreCase(b.name);
                });
                break;
            case SORT_DATE:
                nodes.sort((a, b) -> {
                    if (a.directory != b.directory) {
                        return a.directory ? -1 : 1;
                    }
                    return Long.compare(b.modified, a.modified);
                });
                break;
            default:
                nodes.sort((a, b) -> {
                    if (a.directory != b.directory) {
                        return a.directory ? -1 : 1;
                    }
                    return a.name.compareToIgnoreCase(b.name);
                });
                break;
        }
        return nodes;
    }

    public static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    public static boolean isText(String name) {
        String extension = extension(name);
        switch (extension) {
            case "html":
            case "htm":
            case "css":
            case "js":
            case "mjs":
            case "json":
            case "xml":
            case "txt":
            case "md":
            case "svg":
            case "yml":
            case "yaml":
            case "ts":
            case "jsx":
            case "tsx":
            case "vue":
                return true;
            default:
                return false;
        }
    }

    public static String read(String scId, String relativePath) throws IOException {
        return FileUtil.readFile(resolve(scId, relativePath).getAbsolutePath());
    }

    public static void write(String scId, String relativePath, String content) throws IOException {
        File target = resolve(scId, relativePath);
        File parent = target.getParentFile();
        if (parent != null) {
            FileUtil.makeDir(parent.getAbsolutePath());
        }
        FileUtil.writeFile(target.getAbsolutePath(), content);
    }

    public static void createFile(String scId, String relativePath) throws IOException {
        File target = resolve(scId, relativePath);
        if (target.exists()) {
            throw new IOException("Already exists");
        }
        File parent = target.getParentFile();
        if (parent != null) {
            FileUtil.makeDir(parent.getAbsolutePath());
        }
        FileUtil.writeFile(target.getAbsolutePath(), "");
    }

    public static void createFolder(String scId, String relativePath) throws IOException {
        File target = resolve(scId, relativePath);
        if (target.exists()) {
            throw new IOException("Already exists");
        }
        FileUtil.makeDir(target.getAbsolutePath());
    }

    public static void delete(String scId, String relativePath) throws IOException {
        File target = resolve(scId, relativePath);
        if (!target.exists()) {
            return;
        }
        FileUtil.deleteFile(target.getAbsolutePath());
    }

    public static void rename(String scId, String relativePath, String newName) throws IOException {
        String clean = sanitizeName(newName);
        File source = resolve(scId, relativePath);
        File target = new File(source.getParentFile(), clean);
        if (target.exists()) {
            throw new IOException("A file with that name already exists");
        }
        if (!source.renameTo(target)) {
            throw new IOException("Could not rename");
        }
    }

    public static void copy(String scId, String sourcePath, String targetPath) throws IOException {
        File source = resolve(scId, sourcePath);
        File target = resolve(scId, targetPath);
        if (!source.isDirectory()) {
            FileUtil.copyFile(source.getAbsolutePath(), target.getAbsolutePath());
            return;
        }
        copyDirectory(source, target);
    }

    private static void copyDirectory(File source, File target) throws IOException {
        FileUtil.makeDir(target.getAbsolutePath());
        File[] children = source.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            File destination = new File(target, child.getName());
            if (child.isDirectory()) {
                copyDirectory(child, destination);
            } else {
                FileUtil.copyFile(child.getAbsolutePath(), destination.getAbsolutePath());
            }
        }
    }

    public static void move(String scId, String sourcePath, String targetPath) throws IOException {
        File source = resolve(scId, sourcePath);
        File target = resolve(scId, targetPath);
        if (target.exists()) {
            throw new IOException("Target already exists");
        }
        File parent = target.getParentFile();
        if (parent != null) {
            FileUtil.makeDir(parent.getAbsolutePath());
        }
        if (!source.renameTo(target)) {
            copy(scId, sourcePath, targetPath);
            FileUtil.deleteFile(source.getAbsolutePath());
        }
    }

    public static String sanitizeName(String name) throws IOException {
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty() || clean.contains("/") || clean.contains("\\") || clean.contains("..")) {
            throw new IOException("Invalid name");
        }
        return clean;
    }

    /** Unique file name inside a folder, appending (1), (2)... when needed. */
    public static String uniqueName(String scId, String relativeDir, String name) throws IOException {
        File dir = resolve(scId, relativeDir);
        File candidate = new File(dir, name);
        if (!candidate.exists()) {
            return name;
        }
        String base = name;
        String extension = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            base = name.substring(0, dot);
            extension = name.substring(dot);
        }
        for (int i = 1; i < 1000; i++) {
            String next = base + " (" + i + ")" + extension;
            if (!new File(dir, next).exists()) {
                return next;
            }
        }
        throw new IOException("Could not find a free name");
    }

    public static String importUri(Context context, String scId, Uri uri, String displayName,
                                   String relativeDir) throws IOException {
        String name = sanitizeName(displayName == null ? "imported" : displayName);
        String unique = uniqueName(scId, relativeDir, name);
        File target = new File(resolve(scId, relativeDir), unique);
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
        return unique;
    }

    public static void importZip(Context context, String scId, Uri uri, String relativeDir) throws IOException {
        File root = resolve(scId, relativeDir);
        try (InputStream input = context.getContentResolver().openInputStream(uri);
             ZipInputStream zip = new ZipInputStream(input)) {
            if (input == null) {
                throw new IOException("Cannot read the selected file");
            }
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("/") || name.startsWith("__MACOSX/") || name.contains("../")) {
                    continue;
                }
                File target = new File(root, name);
                String rootPath = root.getCanonicalPath() + File.separator;
                if (!target.getCanonicalPath().startsWith(rootPath)) {
                    continue;
                }
                if (entry.isDirectory()) {
                    FileUtil.makeDir(target.getAbsolutePath());
                    continue;
                }
                File parent = target.getParentFile();
                if (parent != null) {
                    FileUtil.makeDir(parent.getAbsolutePath());
                }
                try (OutputStream output = new FileOutputStream(target)) {
                    byte[] buffer = new byte[16 * 1024];
                    int read;
                    while ((read = zip.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                }
            }
        }
    }

    public static String exportZip(String scId) throws IOException {
        File root = root(scId);
        File backupDir = new File(WebProjectConfig.buildHistoryDir(scId));
        FileUtil.makeDir(backupDir.getAbsolutePath());
        File target = new File(backupDir, "project-" + System.currentTimeMillis() + ".zip");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(target))) {
            addToZip(root, root, zip);
        }
        return target.getAbsolutePath();
    }

    private static void addToZip(File root, File current, ZipOutputStream zip) throws IOException {
        File[] children = current.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            String entryName = root.toURI().relativize(child.toURI()).getPath();
            if (child.isDirectory()) {
                zip.putNextEntry(new ZipEntry(entryName.endsWith("/") ? entryName : entryName + "/"));
                zip.closeEntry();
                addToZip(root, child, zip);
            } else {
                zip.putNextEntry(new ZipEntry(entryName));
                try (InputStream input = new FileInputStream(child)) {
                    byte[] buffer = new byte[16 * 1024];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        zip.write(buffer, 0, read);
                    }
                }
                zip.closeEntry();
            }
        }
    }

    public static List<String> search(String scId, String query) {
        List<String> results = new ArrayList<>();
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        if (needle.isEmpty()) {
            collectTextFiles(root(scId), root(scId), results);
            Collections.sort(results);
            return results;
        }
        collectMatching(root(scId), root(scId), needle, results);
        Collections.sort(results);
        return results;
    }

    private static void collectMatching(File root, File dir, String needle, List<String> out) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            String relative = root.toURI().relativize(child.toURI()).getPath();
            if (child.getName().toLowerCase(Locale.ROOT).contains(needle)) {
                out.add(relative);
            }
            if (child.isDirectory()) {
                collectMatching(root, child, needle, out);
            }
        }
    }

    /** Replaces every occurrence inside the project; returns the number of files changed. */
    public static int replaceInProject(String scId, String query, String replacement) throws IOException {
        List<String> files = new ArrayList<>();
        collectTextFiles(root(scId), root(scId), files);
        int changed = 0;
        for (String relative : files) {
            String content = read(scId, relative);
            if (content.contains(query)) {
                write(scId, relative, content.replace(query, replacement));
                changed++;
            }
        }
        return changed;
    }

    private static void collectTextFiles(File root, File dir, List<String> out) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                collectTextFiles(root, child, out);
            } else if (isText(child.getName())) {
                out.add(root.toURI().relativize(child.toURI()).getPath());
            }
        }
    }

    public static long totalSize(String scId) {
        return sizeOf(root(scId));
    }

    private static long sizeOf(File file) {
        if (file.isFile()) {
            return file.length();
        }
        long total = 0;
        File[] children = file.listFiles();
        if (children != null) {
            for (File child : children) {
                total += sizeOf(child);
            }
        }
        return total;
    }
}
