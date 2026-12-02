package pl.ttc.mytube;

import android.app.Activity;
import android.preference.Preference;
import android.preference.PreferenceCategory;
import android.preference.PreferenceScreen;
import android.preference.SwitchPreference;

import app.morphe.extension.youtube.settings.YouTubeActivityHook;

/** Puts the custom controls at the top of the existing Morphe settings. */
public final class MyTubeSettings {
    private static final String ROOT_KEY = "morphe_settings_root_screen_sort_by_key";
    private static final String CATEGORY_KEY = "mytube_settings_category";

    private MyTubeSettings() { }

    public static void add(Activity activity, PreferenceScreen root) {
        if (activity == null || root == null || !ROOT_KEY.equals(root.getKey())
                || root.findPreference(CATEGORY_KEY) != null) return;

        PreferenceCategory category = new PreferenceCategory(activity);
        category.setKey(CATEGORY_KEY);
        category.setTitle("Ustawienia MyTube");
        category.setOrder(-1000);
        root.addPreference(category);

        SwitchPreference gray = new SwitchPreference(activity);
        gray.setKey(GrayThumbnails.ENABLED_KEY);
        gray.setTitle("Czarno-białe miniatury");
        gray.setSummary("Miniatury poza Historią; odtwarzany film pozostaje kolorowy");
        gray.setPersistent(false);
        gray.setChecked(GrayThumbnails.isEnabled(activity));
        gray.setOrder(0);
        gray.setOnPreferenceChangeListener((preference, value) -> {
            GrayThumbnails.setEnabled(activity, (Boolean) value);
            return true;
        });
        category.addPreference(gray);

        shortcut(activity, category, 1, "Shorts z wybranych kanałów",
                "Lista kanałów, których Shorts mogą się pojawiać", "morphe_settings_screen_09_shorts_sort_by_title");
        shortcut(activity, category, 2, "Filtr kanałów AI",
                "Ogranicz filmy z kanałów oznaczonych jako AI", "morphe_hide_aislist_screen");
        shortcut(activity, category, 3, "Tryb jednorazowego oglądania",
                "Oglądanie bez wpływu na historię i polecenia", "morphe_ghost_play_screen");
    }

    private static void shortcut(Activity activity, PreferenceCategory category, int order,
                                 String title, String summary, String key) {
        Preference item = new Preference(activity);
        item.setKey("mytube_shortcut_" + order);
        item.setTitle(title);
        item.setSummary(summary);
        item.setOrder(order);
        item.setOnPreferenceClickListener(preference -> {
            YouTubeActivityHook.openSettings(activity, key);
            return true;
        });
        category.addPreference(item);
    }
}
