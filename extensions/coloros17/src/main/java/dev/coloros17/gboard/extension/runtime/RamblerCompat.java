package dev.coloros17.gboard.extension.runtime;

import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

/**
 * Recognizes Gboard's Rambler voice UI so the ColorOS theme leaves it alone.
 *
 * <p>Rambler has no view of its own. Its light bar is a shader drawable that Gboard installs as the
 * background of the toolbar's inner view, and Gboard later compares that background by identity to
 * play the closing animation. Replacing it removes the bar and skips the closing animation. The
 * close and confirm buttons reuse the ordinary mic button layout, so tags alone cannot tell them
 * apart from the mic.
 */
final class RamblerCompat {
    private static final String LEFT_SLOT = "key_pos_header_access_points_menu";
    private static final String RIGHT_SLOT = "key_pos_header_power_key";
    private static final String MIC_ICON_TAG = ".icon.for-header-icon.for-mic";
    private static final int MAX_SLOT_DEPTH = 8;

    private RamblerCompat() {
    }

    /**
     * Gboard's animated shader backgrounds (light bar and voice discs) are its only drawables that
     * are {@link AutoCloseable}; no framework or ColorOS drawable is. This survives obfuscation.
     */
    static boolean isLiveAnimation(Drawable drawable) {
        return drawable instanceof AutoCloseable;
    }

    /** Returns the view whose background is Gboard's light bar, or null while no bar is shown. */
    static View findLightBarHost(View view) {
        if (view == null || view.getVisibility() != View.VISIBLE) return null;
        // The bar spans the toolbar; voice discs are also live drawables but sit on single buttons.
        if (isLiveAnimation(view.getBackground()) && view.getWidth() > view.getHeight() * 3) return view;
        if (view instanceof ViewGroup group) {
            for (int i = 0, count = group.getChildCount(); i < count; i++) {
                View found = findLightBarHost(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * Rambler puts its close button, built from the mic layout, in the toolbox menu slot. This holds
     * for every language and also covers the retry state, when the light bar is already gone.
     */
    static boolean isSessionVisible(View header) {
        View slot = findSlot(header, LEFT_SLOT);
        return slot != null && containsVisibleMicIcon(slot);
    }

    /** The confirm or retry button: Gboard owns its disc, icon and colors during a session. */
    static View findConfirmSlot(View header) {
        return findSlot(header, RIGHT_SLOT);
    }

    static boolean isInLeftSlot(View view) {
        View current = view;
        for (int depth = 0; depth < MAX_SLOT_DEPTH && current != null; depth++) {
            if (hasEntryName(current, LEFT_SLOT)) return true;
            current = current.getParent() instanceof View parent ? parent : null;
        }
        return false;
    }

    static boolean isInside(View view, View ancestor) {
        if (ancestor == null) return false;
        View current = view;
        while (current != null) {
            if (current == ancestor) return true;
            current = current.getParent() instanceof View parent ? parent : null;
        }
        return false;
    }

    private static boolean containsVisibleMicIcon(View view) {
        if (view.getVisibility() != View.VISIBLE) return false;
        if (view.getTag() instanceof String tag && tag.startsWith(MIC_ICON_TAG)) return true;
        if (view instanceof ViewGroup group) {
            for (int i = 0, count = group.getChildCount(); i < count; i++) {
                if (containsVisibleMicIcon(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static View findSlot(View view, String entryName) {
        if (view == null || view.getVisibility() != View.VISIBLE) return null;
        if (hasEntryName(view, entryName)) return view;
        if (view instanceof ViewGroup group) {
            for (int i = 0, count = group.getChildCount(); i < count; i++) {
                View found = findSlot(group.getChildAt(i), entryName);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean hasEntryName(View view, String entryName) {
        int id = view.getId();
        // Generated ids have no package byte and are not resources.
        if (id == View.NO_ID || (id >>> 24) == 0) return false;
        try {
            return entryName.equals(view.getResources().getResourceEntryName(id));
        } catch (Resources.NotFoundException ignored) {
            return false;
        }
    }
}
