package pl.ttc.mytube;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.preference.Preference;
import android.preference.PreferenceScreen;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** Local exceptions to the feed Shorts filter. No account data leaves the device. */
public final class ShortsAllowlist {
    private static final String PREFS = "mytube-shorts-exceptions-v1";
    private static final String KEY = "channels";
    private static final String SETTINGS_KEY = "mytube_shorts_allowed_channels";
    private static final String SHORTS_SCREEN_KEY = "morphe_settings_screen_09_shorts_sort_by_title";
    private static volatile Context appContext;
    private static volatile Set<String> allowed = Collections.emptySet();

    private ShortsAllowlist() { }

    public static void install(Activity activity) {
        try {
            Context context = activity.getApplicationContext();
            appContext = context;
            allowed = parse(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, ""));
        } catch (RuntimeException ignored) {
            allowed = Collections.emptySet();
        }
    }

    public static boolean isAllowed(byte[] component) {
        return matches(component, allowed);
    }

    public static boolean hasRules() {
        return !allowed.isEmpty();
    }

    static boolean matches(byte[] component, Set<String> rules) {
        if (component == null || component.length == 0 || rules.isEmpty()) return false;
        String original = new String(component, StandardCharsets.UTF_8);
        String lower = original.toLowerCase(Locale.ROOT);
        for (String rule : rules) {
            boolean channelId = rule.startsWith("UC");
            String text = channelId ? original : lower;
            int index = text.indexOf(rule);
            while (index >= 0) {
                int end = index + rule.length();
                if ((index == 0 || !handleCharacter(text.charAt(index - 1)))
                        && (end == text.length() || !handleCharacter(text.charAt(end)))) return true;
                index = text.indexOf(rule, index + 1);
            }
        }
        return false;
    }

    private static boolean handleCharacter(char ch) {
        return Character.isLetterOrDigit(ch) || ch == '_' || ch == '-' || ch == '.' || ch == '·';
    }

    public static void addSettingsPreference(Activity activity, PreferenceScreen root) {
        if (activity == null || root == null) return;
        Preference shorts = root.findPreference(SHORTS_SCREEN_KEY);
        if (!(shorts instanceof PreferenceScreen)) return;
        PreferenceScreen screen = (PreferenceScreen) shorts;
        if (screen.findPreference(SETTINGS_KEY) != null) return;
        Preference preference = new Preference(activity);
        preference.setKey(SETTINGS_KEY);
        preference.setTitle("Kanały z dozwolonymi Shorts");
        preference.setSummary("Wybierz kanały, których Shorts chcesz widzieć");
        preference.setOrder(-1);
        preference.setOnPreferenceClickListener(clicked -> {
            showEditor(activity);
            return true;
        });
        screen.addPreference(preference);
    }

    public static void showEditor(View view) {
        showEditor(view.getContext());
    }

    private static void showEditor(Context context) {
        if (appContext == null) {
            appContext = context.getApplicationContext();
            allowed = parse(appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, ""));
        }
        EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(4);
        input.setMaxLines(10);
        input.setHint("@kanał lub link do kanału, jeden w wierszu");
        input.setText(String.join("\n", allowed));
        int margin = (int) (20 * context.getResources().getDisplayMetrics().density);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(context);
        frame.setPadding(margin, 0, margin, 0);
        frame.addView(input);
        new AlertDialog.Builder(context)
                .setTitle("Shorts z wybranych kanałów")
                .setMessage("Wpisz @handle, identyfikator UC… lub wklej link do kanału. Pozostałe Shorts będą ukrywane.")
                .setView(frame)
                .setNegativeButton("Anuluj", null)
                .setPositiveButton("Zapisz", (dialog, which) -> save(input.getText().toString()))
                .show();
    }

    private static void save(String value) {
        Context context = appContext;
        if (context == null) return;
        Set<String> parsed = parse(value);
        String normalized = String.join("\n", parsed);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, normalized).apply();
        allowed = parsed;
    }

    static Set<String> parse(String raw) {
        if (raw == null || raw.isEmpty()) return Collections.emptySet();
        LinkedHashSet<String> parsed = new LinkedHashSet<>();
        for (String line : raw.split("[\\n,;]")) {
            String token = line.trim();
            if (token.startsWith("https://")) {
                try {
                    URI uri = URI.create(token);
                    String host = uri.getHost();
                    if (host == null || !(host.equalsIgnoreCase("youtube.com") ||
                            host.equalsIgnoreCase("www.youtube.com") ||
                            host.equalsIgnoreCase("m.youtube.com"))) continue;
                    String path = uri.getPath();
                    if (path == null) continue;
                    if (path.startsWith("/@")) token = path.substring(1).split("/", 2)[0];
                    else if (path.startsWith("/channel/")) token = path.substring(9).split("/", 2)[0];
                    else continue;
                } catch (RuntimeException ignored) {
                    continue;
                }
            }
            if (token.matches("UC[A-Za-z0-9_-]{22}")) parsed.add(token);
            else if (token.matches("@[\\p{L}\\p{N}_.·-]{3,30}")) parsed.add(token.toLowerCase(Locale.ROOT));
            if (parsed.size() >= 50) break;
        }
        return Collections.unmodifiableSet(parsed);
    }
}
