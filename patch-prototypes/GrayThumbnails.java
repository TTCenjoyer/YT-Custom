package pl.ttc.mytube;

import android.app.Activity;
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

/** Removes color from large feed images without changing video playback. */
public final class GrayThumbnails {
    private static final WeakHashMap<View, Boolean> installed = new WeakHashMap<>();
    private static final ColorMatrixColorFilter grayscale;

    static {
        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(0f);
        grayscale = new ColorMatrixColorFilter(matrix);
    }

    private GrayThumbnails() { }

    public static void install(Activity activity) {
        try {
            View root = activity.getWindow().getDecorView();
            if (installed.containsKey(root)) return;
            installed.put(root, Boolean.TRUE);
            Listener listener = new Listener(root, activity.getResources().getDisplayMetrics().density);
            root.getViewTreeObserver().addOnGlobalLayoutListener(listener);
            root.post(new Runnable() {
                @Override public void run() { listener.onGlobalLayout(); }
            });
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
            long now = SystemClock.uptimeMillis();
            if (now - lastScan < 250) return;
            lastScan = now;
            View start = root.get();
            if (start == null) return;
            try {
                ArrayDeque<View> queue = new ArrayDeque<>();
                queue.add(start);
                int visited = 0;
                while (!queue.isEmpty() && visited++ < 6000) {
                    View view = queue.removeFirst();
                    if (view instanceof ImageView) {
                        ImageView image = (ImageView) view;
                        if (image.getDrawable() != null && image.getWidth() >= 88 * density
                                && image.getHeight() >= 68 * density
                                && image.getColorFilter() != grayscale) {
                            image.setColorFilter(grayscale);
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
