package scr.s73.retrochat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.*;
import android.media.ExifInterface;
import android.os.Build;
import android.os.Environment;
import android.widget.Toast;
import java.io.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Attachment helpers mirroring main.m. Files are copied into app storage so history stays valid. */
class Attachments {
    static final long MAX_BYTES = 15L * 1024 * 1024;
    private static final List<String> IMAGE = Arrays.asList("jpg","jpeg","png","gif","bmp");
    private static final List<String> TEXT = Arrays.asList(("txt text md markdown csv tsv json xml html htm css js m h c cc cpp hpp sh bash zsh "
        + "log plist yaml yml ini cfg conf py rb java swift sql diff patch toml properties gradle kt rs go php").split(" "));

    static String ext(String name) { return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.US); }
    static boolean isImage(String n) { return n.indexOf('.') >= 0 && IMAGE.contains(ext(n)); }
    static boolean isPdf(String n) { return n.toLowerCase(Locale.US).endsWith(".pdf"); }
    static boolean isText(String n) { return n.endsWith("Makefile") || n.indexOf('.') >= 0 && TEXT.contains(ext(n)); }
    /** PDF pages can only be rendered on Android 5.0 and later. */
    static boolean supported(String n) { return isImage(n) || isText(n) || isPdf(n) && Build.VERSION.SDK_INT >= 21; }

    static File newFile(Context c, String extension) {
        File dir = new File(c.getFilesDir(), "attachments");
        dir.mkdirs();
        return new File(dir, UUID.randomUUID().toString() + "." + extension);
    }

    static JSONObject entry(String name, File file) throws Exception {
        return new JSONObject().put("name", name).put("path", file.getAbsolutePath());
    }

    static void copy(InputStream in, File dest) throws IOException {
        OutputStream out = new FileOutputStream(dest);
        boolean done = false;
        try {
            byte[] buffer = new byte[8192];
            long total = 0;
            for (int n; (n = in.read(buffer)) > 0; ) {
                if ((total += n) > MAX_BYTES) throw new IOException("File is larger than 15 MB.");
                out.write(buffer, 0, n);
            }
            done = true;
        } finally {
            out.close();
            in.close();
            if (!done) dest.delete();
        }
    }

    /** Decodes an image no larger than max pixels on its longest side, upright. */
    static Bitmap image(String path, int max) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        int longest = Math.max(o.outWidth, o.outHeight);
        if (longest <= 0) return null;
        o.inSampleSize = 1;
        while (longest / (o.inSampleSize * 2) >= max) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap b = BitmapFactory.decodeFile(path, o);
        if (b == null) return null;
        Matrix m = new Matrix();
        float scale = Math.min(1f, max / (float) Math.max(b.getWidth(), b.getHeight()));
        m.postScale(scale, scale);
        try {
            int turn = new ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            if (turn == ExifInterface.ORIENTATION_ROTATE_90) m.postRotate(90);
            else if (turn == ExifInterface.ORIENTATION_ROTATE_180) m.postRotate(180);
            else if (turn == ExifInterface.ORIENTATION_ROTATE_270) m.postRotate(270);
        } catch (IOException ignored) {}
        return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
    }

    static void saveJpeg(Bitmap b, File dest, int quality) throws IOException {
        OutputStream out = new FileOutputStream(dest);
        try { if (!b.compress(Bitmap.CompressFormat.JPEG, quality, out)) throw new IOException("Could not save image."); }
        finally { out.close(); }
    }

    static String readText(String path, int limit) throws IOException {
        Reader in = new InputStreamReader(new FileInputStream(path), "UTF-8");
        try {
            StringBuilder s = new StringBuilder();
            char[] buffer = new char[4096];
            for (int n; s.length() < limit && (n = in.read(buffer)) > 0; ) s.append(buffer, 0, n);
            return s.length() > limit ? s.substring(0, limit) : s.toString();
        } finally { in.close(); }
    }

    /** android.util.Base64 needs API 8, and this app supports API 5. */
    static String base64(byte[] d) {
        char[] t = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();
        StringBuilder s = new StringBuilder((d.length + 2) / 3 * 4);
        for (int i = 0; i < d.length; i += 3) {
            int v = (d[i] & 255) << 16 | (i+1 < d.length ? (d[i+1] & 255) << 8 : 0) | (i+2 < d.length ? d[i+2] & 255 : 0);
            s.append(t[v >> 18]).append(t[v >> 12 & 63])
             .append(i+1 < d.length ? t[v >> 6 & 63] : '=').append(i+2 < d.length ? t[v & 63] : '=');
        }
        return s.toString();
    }

    private static void addImagePart(JSONArray parts, Bitmap b) throws Exception {
        if (b == null) return;
        Bitmap flat = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.RGB_565);
        Canvas canvas = new Canvas(flat);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(b, 0, 0, null);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        flat.compress(Bitmap.CompressFormat.JPEG, 72, bytes);
        parts.put(new JSONObject().put("type", "image_url")
            .put("image_url", new JSONObject().put("url", "data:image/jpeg;base64," + base64(bytes.toByteArray()))));
    }

    /** The "content" value sent to the API: a string, or an array when there are images. */
    static Object content(JSONObject message) throws Exception {
        StringBuilder text = new StringBuilder(message.optString("content"));
        JSONArray files = message.optJSONArray("attachments"), parts = new JSONArray();
        for (int i = 0; files != null && i < files.length(); i++) {
            JSONObject f = files.getJSONObject(i);
            String path = f.optString("path"), name = f.optString("name");
            if (!new File(path).exists()) continue;
            if (isText(path)) {
                text.append("\n\n--- Attached file: ").append(name).append(" ---\n")
                    .append(readText(path, 100000)).append("\n--- End of ").append(name).append(" ---");
            } else if (isImage(path)) addImagePart(parts, image(path, 1200));
            else if (isPdf(path) && Build.VERSION.SDK_INT >= 21)
                for (Bitmap page : PdfPages.render(path, 5, 1200)) addImagePart(parts, page);
        }
        if (parts.length() == 0) return text.toString();
        JSONArray all = new JSONArray().put(new JSONObject().put("type", "text").put("text", text.toString()));
        for (int i = 0; i < parts.length(); i++) all.put(parts.get(i));
        return all;
    }

    static Bitmap thumbnail(String path) {
        try {
            if (isImage(path)) return image(path, 240);
            if (isPdf(path) && Build.VERSION.SDK_INT >= 21) {
                List<Bitmap> pages = PdfPages.render(path, 1, 240);
                if (pages.size() > 0) return pages.get(0);
            }
        } catch (Exception ignored) {} catch (OutOfMemoryError ignored) {}
        return null;
    }

    interface Picked { void files(List<File> files); }

    /** Multi-select file browser, like FilesBrowser on iOS. Old Android has no system file picker. */
    static void browse(final Activity a, final File dir, final LinkedHashSet<File> chosen, final Picked done) {
        final List<File> items = new ArrayList<File>();
        File[] found = dir.listFiles();
        if (found != null) for (File f : found)
            if (!f.getName().startsWith(".") && (f.isDirectory() || supported(f.getName()) && f.length() <= MAX_BYTES)) items.add(f);
        Collections.sort(items, new Comparator<File>() { public int compare(File x, File y) {
            if (x.isDirectory() != y.isDirectory()) return x.isDirectory() ? -1 : 1;
            return x.getName().compareToIgnoreCase(y.getName());
        }});
        final File root = Environment.getExternalStorageDirectory();
        final boolean up = !dir.equals(root) && dir.getParentFile() != null;
        final CharSequence[] labels = new CharSequence[items.size() + (up ? 1 : 0)];
        if (up) labels[0] = "‹ Up";
        for (int i = 0; i < items.size(); i++) {
            File f = items.get(i);
            labels[i + (up ? 1 : 0)] = f.isDirectory() ? f.getName() + "/" : (chosen.contains(f) ? "✓ " : "") + f.getName();
        }
        AlertDialog.Builder b = new AlertDialog.Builder(a).setTitle(dir.equals(root) ? "Files" : dir.getName())
            .setPositiveButton("Done", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { done.files(new ArrayList<File>(chosen)); }})
            .setNegativeButton("Cancel", null);
        if (labels.length == 0) b.setMessage("No supported files found.");
        else b.setItems(labels, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                if (up && which == 0) { browse(a, dir.getParentFile(), chosen, done); return; }
                File f = items.get(which - (up ? 1 : 0));
                if (f.isDirectory()) browse(a, f, chosen, done);
                else {
                    if (!chosen.remove(f)) chosen.add(f);
                    browse(a, dir, chosen, done);
                }
            }});
        if (found == null) Toast.makeText(a, "This folder cannot be read.", Toast.LENGTH_SHORT).show();
        b.show();
    }
}
