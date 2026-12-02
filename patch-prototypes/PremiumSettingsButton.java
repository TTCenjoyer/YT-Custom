package pl.ttc.mytube;

import android.app.Activity;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;

import app.morphe.extension.youtube.patches.utils.ProtoNode;
import app.morphe.extension.youtube.settings.YouTubeActivityHook;
import app.morphe.extension.youtube.shared.NavigationBar;

/** Reuses the Premium button in the You tab as the entrance to MyTube settings. */
public final class PremiumSettingsButton {
    private static final String LABEL = "Ustawienia MyTube";
    private static final byte[] PREMIUM_BROWSE = "SPunlimited".getBytes(StandardCharsets.US_ASCII);
    private static final WeakHashMap<View, Boolean> installed = new WeakHashMap<>();

    private PremiumSettingsButton() { }

    public static byte[] renameHeader(byte[] bytes) {
        if (bytes == null || !contains(bytes, PREMIUM_BROWSE)) return bytes;
        try {
            List<ProtoNode> nodes = ProtoNode.parse(bytes);
            if (nodes == null) return bytes;
            boolean changed = false;
            for (ProtoNode node : ProtoNode.textNodes(nodes)) {
                String value = node.getText();
                if (isPremiumLabel(value)) {
                    node.setText(LABEL);
                    changed = true;
                }
            }
            return changed ? ProtoNode.write(nodes) : bytes;
        } catch (Exception ignored) {
            return bytes;
        }
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        outer: for (int i = 0; i <= haystack.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) continue outer;
            }
            return true;
        }
        return false;
    }

    static boolean isPremiumLabel(String value) {
        if (value == null || value.length() > 80 || value.indexOf('/') >= 0
                || value.indexOf(':') >= 0 || value.indexOf('_') >= 0) return false;
        return value.toLowerCase(Locale.ROOT).contains("premium");
    }

    public static void install(Activity activity) {
        try {
            View root = activity.getWindow().getDecorView();
            if (installed.put(root, Boolean.TRUE) != null) return;
            Listener listener = new Listener(root);
            root.getViewTreeObserver().addOnGlobalLayoutListener(listener);
            root.post(listener::scan);
        } catch (RuntimeException ignored) {
            // A visual shortcut must not stop the app from opening.
        }
    }

    private static final class Listener implements ViewTreeObserver.OnGlobalLayoutListener {
        private final WeakReference<View> root;
        private final int headerLimit;
        private final int maxButtonHeight;
        private long lastScan;

        Listener(View root) {
            this.root = new WeakReference<>(root);
            float density = root.getResources().getDisplayMetrics().density;
            headerLimit = (int) (320 * density);
            maxButtonHeight = (int) (90 * density);
        }

        @Override public void onGlobalLayout() {
            scan();
        }

        void scan() {
            long now = SystemClock.uptimeMillis();
            if (now - lastScan < 200) return;
            lastScan = now;
            if (NavigationBar.NavigationButton.getSelectedNavigationButton()
                    != NavigationBar.NavigationButton.LIBRARY) return;
            View start = root.get();
            if (start == null) return;
            ArrayDeque<View> queue = new ArrayDeque<>();
            queue.add(start);
            int visited = 0;
            while (!queue.isEmpty() && visited++ < 4000) {
                View view = queue.removeFirst();
                CharSequence description = view.getContentDescription();
                boolean match = description != null && isTarget(description.toString());
                if (view instanceof TextView) {
                    TextView text = (TextView) view;
                    CharSequence label = text.getText();
                    if (label != null && isTarget(label.toString())) {
                        match = true;
                    }
                }
                if (match && view.isShown()) {
                    View target = clickableParent(view);
                    int[] location = new int[2];
                    target.getLocationOnScreen(location);
                    if (location[1] < headerLimit && target.getHeight() <= maxButtonHeight
                            && target.getWidth() < start.getWidth() * 0.85f) {
                        if (view instanceof TextView && !LABEL.contentEquals(((TextView) view).getText())) {
                            ((TextView) view).setText(LABEL);
                        }
                        target.setContentDescription(LABEL);
                        target.setOnClickListener(clicked -> YouTubeActivityHook.openSettings(clicked.getContext(), null));
                        target.setClickable(true);
                    }
                }
                if (view instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) view;
                    for (int i = 0, n = group.getChildCount(); i < n; i++) queue.add(group.getChildAt(i));
                }
            }
        }
    }

    private static boolean isTarget(String value) {
        return LABEL.equals(value) || isPremiumLabel(value);
    }

    private static View clickableParent(View view) {
        View current = view;
        for (int i = 0; i < 4; i++) {
            if (current.isClickable()) return current;
            if (!(current.getParent() instanceof View)) break;
            current = (View) current.getParent();
        }
        return view;
    }
}
