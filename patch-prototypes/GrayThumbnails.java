package pl.ttc.mytube;

import android.app.Activity;
import android.content.Context;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.WeakHashMap;

import app.morphe.extension.youtube.patches.components.LayoutComponentsFilter;

/** Makes feed thumbnails monochrome while preserving History and video playback. */
public final class GrayThumbnails {
    public static final String PREFERENCES = "mytube_preferences";
    public static final String ENABLED_KEY = "grayscale_thumbnails";
    private static final WeakHashMap<View, Listener> installed = new WeakHashMap<>();
    private static final WeakHashMap<ImageView, ColorFilter> originals = new WeakHashMap<>();
    private static final ColorMatrixColorFilter grayscale;

    static {
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(0f);
        grayscale = new ColorMatrixColorFilter(matrix);
    }

    private GrayThumbnails() { }

    public static boolean isEnabled(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .getBoolean(ENABLED_KEY, true);
    }

    public static void setEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
                .edit().putBoolean(ENABLED_KEY, enabled).apply();
        for (Listener listener : installed.values()) {
            if (listener != null) listener.scan(true);
        }
    }

    public static void install(Activity activity) {
        try {
            View root = activity.getWindow().getDecorView();
            Listener listener = installed.get(root);
            if (listener == null) {
                listener = new Listener(root, activity.getResources().getDisplayMetrics().density);
                installed.put(root, listener);
                root.getViewTreeObserver().addOnGlobalLayoutListener(listener);
            }
            final Listener current = listener;
            root.post(() -> current.scan(true));
        } catch (Throwable ignored) {
            // A thumbnail filter must never stop the player from opening.
        }
    }

    private static final class Listener implements ViewTreeObserver.OnGlobalLayoutListener {
        private final WeakReference<View> root;
        private final float density;
        private long lastScan;

        Listener(View root, float density) {
            this.root = new WeakReference<>(root);
            this.density = density;
        }

        @Override public void onGlobalLayout() {
            scan(false);
        }

        void scan(boolean force) {
            long now = SystemClock.uptimeMillis();
            if (!force && now - lastScan < 250) return;
            lastScan = now;
            View start = root.get();
            if (start == null) return;
            try {
                boolean gray = isEnabled(start.getContext()) && !LayoutComponentsFilter.isHistoryBrowse();
                ArrayDeque<View> queue = new ArrayDeque<>();
                queue.add(start);
                int visited = 0;
                while (!queue.isEmpty() && visited++ < 6000) {
                    View view = queue.removeFirst();
                    if (view instanceof ImageView) {
                        ImageView image = (ImageView) view;
                        if (!gray) {
                            if (originals.containsKey(image)) image.setColorFilter(originals.remove(image));
                        } else if (image.getDrawable() != null && image.getWidth() >= 88 * density
                                && image.getHeight() >= 68 * density) {
                            if (!originals.containsKey(image)) originals.put(image, image.getColorFilter());
                            if (image.getColorFilter() != grayscale) image.setColorFilter(grayscale);
                        }
                    } else if (view instanceof ViewGroup) {
                        ViewGroup group = (ViewGroup) view;
                        for (int i = 0, n = group.getChildCount(); i < n; i++) {
                            queue.addLast(group.getChildAt(i));
                        }
                    }
                }
            } catch (Throwable ignored) {
                // YouTube can replace a feed while it is being traversed.
            }
        }
    }
}
