package scr.s73.retrochat;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import java.util.regex.*;
import javax.net.ssl.*;
import org.json.*;

/** Checks GitHub Releases, downloads the APK and hands it to Android's package installer. */
class Updater {
    static final String REPO = "fidgetsetc/retrochat";

    static long installed(Context c) {
        int id = c.getResources().getIdentifier("build_stamp", "string", c.getPackageName());
        try { return Long.parseLong(c.getString(id)); } catch (Exception e) { return 0; }
    }
    static void check(final Activity a, final boolean manual) {
        final Handler h = new Handler();
        final boolean rolling = a.getSharedPreferences("retrochat",0).getBoolean("rolling", false);
        if (manual) say(a, "Checking for updates…");
        new Thread() { public void run() {
            try {
                String base = "https://api.github.com/repos/" + REPO + "/releases?per_page=100";
                JSONArray list = new JSONArray(text(base));
                long best = installed(a); String apk = null;
                for (int i=0;i<list.length();i++) {
                    JSONObject r = list.getJSONObject(i);
                    String tag = r.optString("tag_name");
                    boolean channelMatch = rolling ? (tag.startsWith("rolling-") || r.optBoolean("prerelease")) : tag.startsWith("stable-v");
                    Matcher m = Pattern.compile("build-stamp: (\\d+)").matcher(r.optString("body"));
                    if (!channelMatch || r.optBoolean("draft") || !m.find() || Long.parseLong(m.group(1)) <= best) continue;
                    JSONArray files = r.getJSONArray("assets");
                    for (int j=0;j<files.length();j++) {
                        String url = files.getJSONObject(j).optString("browser_download_url");
                        if (url.startsWith("https://github.com/" + REPO + "/") && url.endsWith(".apk")) { apk = url; best = Long.parseLong(m.group(1)); }
                    }
                }
                final String found = apk;
                h.post(new Runnable() { public void run() {
                    if (a.isFinishing()) return;
                    if (found != null) offer(a, found); else if (manual) say(a, "No newer version found.");
                }});
            } catch (final Exception e) {
                if (manual) h.post(new Runnable() { public void run() { say(a, "Could not check: " + e.getMessage()); browse(a); }});
            }
        }}.start();
    }
    private static void offer(final Activity a, final String url) {
        new AlertDialog.Builder(a).setTitle("Update available").setMessage("Download it from GitHub and install?")
            .setNegativeButton("Later", null)
            .setPositiveButton("Download", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { download(a, url); }}).show();
    }
    private static void download(final Activity a, final String url) {
        final Handler h = new Handler();
        say(a, "Downloading…");
        new Thread() { public void run() {
            try {
                File file = new File(Environment.getExternalStorageDirectory(), "RetroChat/update.apk");
                file.getParentFile().mkdirs();
                InputStream in = open(url); OutputStream out = new FileOutputStream(file);
                try { byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0) out.write(b, 0, n); }
                finally { in.close(); out.close(); }
                final Uri apkUri = Uri.parse("content://" + a.getPackageName() + ".apkprovider/update.apk");
                final Intent install = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(apkUri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                h.post(new Runnable() { public void run() {
                    try { a.startActivity(install); }
                    catch (Exception e) { say(a, "Could not open package installer: " + e.getMessage()); browse(a); }
                }});
            } catch (final Exception e) {
                h.post(new Runnable() { public void run() { say(a, "Download failed: " + e.getMessage()); browse(a); }});
            }
        }}.start();
    }
    private static void browse(Activity a) {
        try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/" + REPO + "/releases"))); }
        catch (Exception ignored) {}
    }
    private static void say(Context c, String s) { Toast.makeText(c, s, 1).show(); }

    private static InputStream open(String url) throws Exception {
        HttpsURLConnection c = (HttpsURLConnection)new URL(url).openConnection();
        // Android 4.1 to 4.4 supports TLS 1.2 but leaves it off, and GitHub requires it.
        if (Build.VERSION.SDK_INT >= 16 && Build.VERSION.SDK_INT < 21) c.setSSLSocketFactory(new Tls12());
        c.setConnectTimeout(20000); c.setReadTimeout(60000);
        c.setRequestProperty("User-Agent", "RetroChat");
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
        return c.getInputStream();
    }
    private static String text(String url) throws Exception {
        BufferedReader r = new BufferedReader(new InputStreamReader(open(url), "UTF-8"));
        StringBuilder s = new StringBuilder(); String line;
        while ((line = r.readLine()) != null) s.append(line);
        r.close(); return s.toString();
    }
    private static class Tls12 extends SSLSocketFactory {
        private final SSLSocketFactory f = (SSLSocketFactory)SSLSocketFactory.getDefault();
        private Socket on(Socket s) { ((SSLSocket)s).setEnabledProtocols(new String[]{"TLSv1.2"}); return s; }
        public String[] getDefaultCipherSuites() { return f.getDefaultCipherSuites(); }
        public String[] getSupportedCipherSuites() { return f.getSupportedCipherSuites(); }
        public Socket createSocket(Socket s, String h, int p, boolean close) throws IOException { return on(f.createSocket(s,h,p,close)); }
        public Socket createSocket(String h, int p) throws IOException { return on(f.createSocket(h,p)); }
        public Socket createSocket(String h, int p, InetAddress a, int lp) throws IOException { return on(f.createSocket(h,p,a,lp)); }
        public Socket createSocket(InetAddress h, int p) throws IOException { return on(f.createSocket(h,p)); }
        public Socket createSocket(InetAddress h, int p, InetAddress a, int lp) throws IOException { return on(f.createSocket(h,p,a,lp)); }
    }
}
