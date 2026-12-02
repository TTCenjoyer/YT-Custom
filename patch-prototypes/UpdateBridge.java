package pl.ttc.mytube;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.preference.Preference;
import android.preference.PreferenceGroup;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Arrays;

/** Manual, per-app GitHub update check. Installation is always confirmed by Android. */
public final class UpdateBridge {
    private static final String VIDEO = "app.morphe.android.youtube";
    private static final String MUSIC = "app.morphe.android.apps.youtube.music";
    private static final String FEED = "https://raw.githubusercontent.com/TTCenjoyer/YT-Custom/refs/heads/patched-original-icons/updates/";
    private static final String PREFS = "mytube-updates-v1";
    private static final String FILE = "mytube-update.apk";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    // Increase independently in the corresponding APK whenever a newer update is published.
    private static final int VIDEO_BUILD = 3;
    private static final int MUSIC_BUILD = 2;

    private UpdateBridge() { }

    public static void addPreference(Activity activity, PreferenceGroup group) {
        if (activity == null || group == null || group.findPreference("mytube_check_updates") != null) return;
        Preference item = new Preference(activity);
        item.setKey("mytube_check_updates");
        item.setTitle("Sprawdź aktualizacje");
        item.setSummary("Pobierz nowszą wersję z GitHuba i zatwierdź instalację");
        item.setOrder(-999);
        item.setOnPreferenceClickListener(p -> { check(activity); return true; });
        group.addPreference(item);
    }

    public static void check(Activity activity) {
        String kind = kind(activity.getPackageName());
        if (kind == null) {
            message(activity, "Aktualizacje", "Nieznany pakiet aplikacji.");
            return;
        }
        if (resumeDownload(activity)) return;
        final AlertDialog progress = new AlertDialog.Builder(activity)
                .setTitle("Sprawdzam aktualizacje")
                .setMessage("Łączę się z GitHubem…")
                .setNegativeButton("Anuluj", (dialog, which) -> dialog.dismiss())
                .show();
        new Thread(() -> {
            try {
                JSONObject feed = readFeed(kind);
                String packageName = feed.getString("package");
                int build = feed.getInt("build");
                long versionCode = feed.getLong("versionCode");
                long size = feed.getLong("size");
                String sha = feed.getString("sha256").toLowerCase();
                String url = feed.getString("apkUrl");
                if (!packageName.equals(activity.getPackageName()) || !sha.matches("[0-9a-f]{64}")
                        || size < 1_000_000L || size > 300_000_000L || !trustedUrl(url)) {
                    throw new IllegalStateException("Nieprawidłowe dane wydania");
                }
                long installed = installedVersionCode(activity);
                MAIN.post(() -> {
                    if (!activity.isFinishing()) progress.dismiss();
                    if (build <= currentBuild(kind) || versionCode < installed) {
                        message(activity, "Aktualna wersja", "Nie ma nowszej aktualizacji tej aplikacji.");
                    } else {
                        String mb = String.format(java.util.Locale.forLanguageTag("pl-PL"), "%.1f", size / 1048576.0);
                        new AlertDialog.Builder(activity).setTitle("Dostępna aktualizacja")
                                .setMessage("Pobrać " + mb + " MB? Android poprosi potem o zatwierdzenie instalacji.")
                                .setNegativeButton("Później", null)
                                .setPositiveButton("Pobierz", (d, w) -> download(activity, url, sha, size, packageName, versionCode, build))
                                .show();
                    }
                });
            } catch (Exception ex) {
                MAIN.post(() -> {
                    progress.dismiss();
                    message(activity, "Nie udało się sprawdzić", "Sprawdź połączenie z internetem i spróbuj ponownie.");
                });
            }
        }, "mytube-update-check").start();
    }

    private static JSONObject readFeed(String kind) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(FEED + kind + ".json").openConnection();
        conn.setConnectTimeout(12000);
        conn.setReadTimeout(12000);
        conn.setRequestProperty("User-Agent", "MyTube-Updates/1");
        try {
            if (conn.getResponseCode() != 200) throw new IllegalStateException("HTTP " + conn.getResponseCode());
            try (InputStream input = conn.getInputStream()) {
                byte[] data = new byte[32769];
                int used = 0, count;
                while (used < data.length && (count = input.read(data, used, data.length - used)) > 0) used += count;
                if (used == data.length) throw new IllegalStateException("Za duży plik metadanych");
                return new JSONObject(new String(data, 0, used, java.nio.charset.StandardCharsets.UTF_8));
            }
        } finally { conn.disconnect(); }
    }

    private static boolean trustedUrl(String url) {
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme()) && "github.com".equals(uri.getHost())
                    && uri.getPath().startsWith("/TTCenjoyer/YT-Custom/releases/download/")
                    && uri.getPath().endsWith(".apk");
        } catch (Exception ex) { return false; }
    }

    private static void download(Activity activity, String url, String sha, long size,
                                 String packageName, long versionCode, int build) {
        try {
            DownloadManager manager = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
            SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long previous = prefs.getLong("downloadId", -1);
            if (previous != -1) manager.remove(previous);
            File dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) throw new IllegalStateException("Brak katalogu pobierania");
            new File(dir, FILE).delete();
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle("Aktualizacja " + (VIDEO.equals(packageName) ? "MyTube" : "MyTube Music"));
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, FILE);
            request.setMimeType("application/vnd.android.package-archive");
            long id = manager.enqueue(request);
            prefs.edit().putLong("downloadId", id).putString("sha", sha)
                    .putLong("size", size).putLong("versionCode", versionCode).putInt("build", build).apply();
            Toast.makeText(activity, "Pobieram aktualizację. Po pobraniu otworzy się instalator Androida.", Toast.LENGTH_LONG).show();
            pollDownload(activity, id, 0);
        } catch (Exception ex) {
            message(activity, "Pobieranie nieudane", "Nie można rozpocząć pobierania aktualizacji.");
        }
    }

    private static boolean resumeDownload(Activity activity) {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long id = prefs.getLong("downloadId", -1);
        if (id == -1) return false;
        DownloadManager manager = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        String kind = kind(activity.getPackageName());
        if (kind != null && prefs.getInt("build", 0) <= currentBuild(kind)) {
            manager.remove(id);
            prefs.edit().remove("downloadId").apply();
            return false;
        }
        try (Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(id))) {
            if (cursor == null || !cursor.moveToFirst()) {
                prefs.edit().remove("downloadId").apply();
                return false;
            }
            int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
            if (status == DownloadManager.STATUS_PENDING || status == DownloadManager.STATUS_RUNNING
                    || status == DownloadManager.STATUS_PAUSED) {
                message(activity, "Pobieranie trwa", "Poczekaj na zakończenie pobierania i spróbuj ponownie.");
                return true;
            }
            if (status != DownloadManager.STATUS_SUCCESSFUL) {
                manager.remove(id);
                prefs.edit().remove("downloadId").apply();
                message(activity, "Pobieranie nieudane", "Spróbuj ponownie.");
                return true;
            }
            File dir = activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) throw new IllegalStateException("Brak pobranego pliku");
            File file = new File(dir, FILE);
            AlertDialog verifying = new AlertDialog.Builder(activity)
                    .setTitle("Sprawdzam plik").setMessage("Weryfikuję podpis i sumę aktualizacji…").create();
            verifying.show();
            new Thread(() -> {
                boolean valid = verify(activity, file, prefs.getString("sha", ""), prefs.getLong("size", -1),
                        prefs.getLong("versionCode", -1));
                MAIN.post(() -> {
                    verifying.dismiss();
                    if (!valid) {
                        manager.remove(id);
                        prefs.edit().remove("downloadId").apply();
                        message(activity, "Błędny plik", "Aktualizacja nie przeszła kontroli bezpieczeństwa.");
                    } else {
                        openInstaller(activity, manager, id);
                    }
                });
            }, "mytube-update-verify").start();
            return true;
        } catch (Exception ex) {
            message(activity, "Nie udało się otworzyć instalatora", "Spróbuj ponownie lub pobierz APK z GitHuba.");
            return true;
        }
    }

    private static void pollDownload(Activity activity, long id, int attempt) {
        if (attempt > 300 || activity.isFinishing()) return;
        DownloadManager manager = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        try (Cursor cursor = manager.query(new DownloadManager.Query().setFilterById(id))) {
            if (cursor != null && cursor.moveToFirst()) {
                int status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                if (status == DownloadManager.STATUS_SUCCESSFUL || status == DownloadManager.STATUS_FAILED) {
                    resumeDownload(activity);
                    return;
                }
            }
        } catch (Exception ignored) { return; }
        MAIN.postDelayed(() -> pollDownload(activity, id, attempt + 1), 2000);
    }

    private static void openInstaller(Activity activity, DownloadManager manager, long id) {
        try {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                new AlertDialog.Builder(activity).setTitle("Zezwól na instalację")
                        .setMessage("Zezwól MyTube na instalowanie aktualizacji, wróć i stuknij „Sprawdź aktualizacje” ponownie.")
                        .setNegativeButton("Anuluj", null)
                        .setPositiveButton("Otwórz ustawienia", (d, w) -> activity.startActivity(new Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.getPackageName()))))
                        .show();
                return;
            }
            Uri uri = manager.getUriForDownloadedFile(id);
            if (uri == null) throw new IllegalStateException("Brak pobranego pliku");
            Intent install = new Intent(Intent.ACTION_INSTALL_PACKAGE);
            install.setDataAndType(uri, "application/vnd.android.package-archive");
            install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(install);
        } catch (Exception ex) {
            message(activity, "Nie udało się otworzyć instalatora", "Spróbuj ponownie lub pobierz APK z GitHuba.");
        }
    }

    private static boolean verify(Activity activity, File file, String sha, long size, long expectedCode) {
        if (file == null || !file.isFile() || file.length() != size || !sha.matches("[0-9a-f]{64}")) return false;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = new java.io.FileInputStream(file)) {
                byte[] chunk = new byte[65536];
                int count;
                while ((count = input.read(chunk)) != -1) digest.update(chunk, 0, count);
            }
            if (!sha.equals(hex(digest.digest()))) return false;
            PackageManager pm = activity.getPackageManager();
            int flags = PackageManager.GET_SIGNING_CERTIFICATES;
            PackageInfo archive = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags);
            PackageInfo installed = pm.getPackageInfo(activity.getPackageName(), flags);
            if (archive == null || archive.signingInfo == null || installed.signingInfo == null
                    || !activity.getPackageName().equals(archive.packageName)
                    || archive.getLongVersionCode() != expectedCode
                    || expectedCode < installed.getLongVersionCode()) return false;
            Signature[] a = archive.signingInfo.getApkContentsSigners();
            Signature[] b = installed.signingInfo.getApkContentsSigners();
            return a.length == 1 && b.length == 1 && Arrays.equals(a[0].toByteArray(), b[0].toByteArray());
        } catch (Exception ex) { return false; }
    }

    private static long installedVersionCode(Activity activity) throws Exception {
        return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).getLongVersionCode();
    }

    private static String kind(String packageName) {
        return VIDEO.equals(packageName) ? "video" : MUSIC.equals(packageName) ? "music" : null;
    }

    private static int currentBuild(String kind) { return "video".equals(kind) ? VIDEO_BUILD : MUSIC_BUILD; }

    private static String hex(byte[] bytes) {
        char[] chars = "0123456789abcdef".toCharArray();
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) { out.append(chars[(value >>> 4) & 15]).append(chars[value & 15]); }
        return out.toString();
    }

    private static void message(Activity activity, String title, String body) {
        if (!activity.isFinishing()) new AlertDialog.Builder(activity).setTitle(title).setMessage(body)
                .setPositiveButton("OK", null).show();
    }
}
