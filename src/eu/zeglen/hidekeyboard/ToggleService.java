package eu.zeglen.hidekeyboard;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityService.SoftKeyboardController;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import java.util.List;

/**
 * Accessibility service whose only job is to switch the keyboard.
 * It cannot read the screen (canRetrieveWindowContent=false) and receives no events.
 */
public final class ToggleService extends AccessibilityService {

    private static final String PREFS = "toggle";
    private static final String KEY_PREVIOUS = "previous_ime";
    private static final String[] FALLBACK_PACKAGES = {
            "com.google.android.inputmethod.latin",   // Gboard
            "com.samsung.android.honeyboard",         // Samsung Keyboard
    };
    private static final long PENDING_TIMEOUT_MS = 5000;

    private static volatile ToggleService instance;
    private static volatile long pendingToggleAt;

    static ToggleService get() {
        return instance;
    }

    /** True if the user turned this service on in Accessibility settings. */
    static boolean isEnabled(Context context) {
        String list = Settings.Secure.getString(context.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (list == null) {
            return false;
        }
        ComponentName me = new ComponentName(context, ToggleService.class);
        TextUtils.SimpleStringSplitter splitter = new TextUtils.SimpleStringSplitter(':');
        splitter.setString(list);
        for (String entry : splitter) {
            if (me.equals(ComponentName.unflattenFromString(entry))) {
                return true;
            }
        }
        return false;
    }

    /** Asks for a toggle as soon as the service connects (cold process start). */
    static void requestToggleOnConnect() {
        pendingToggleAt = SystemClock.elapsedRealtime();
    }

    /** True if a requested toggle was not consumed yet; clears the request. */
    static boolean takeStalePending() {
        boolean stale = pendingToggleAt != 0;
        pendingToggleAt = 0;
        return stale;
    }

    @Override
    protected void onServiceConnected() {
        instance = this;
        long at = pendingToggleAt;
        pendingToggleAt = 0;
        if (at != 0 && SystemClock.elapsedRealtime() - at < PENDING_TIMEOUT_MS) {
            toggleSoon();
        }
    }

    @Override
    public boolean onUnbind(Intent intent) {
        clearInstance();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        clearInstance();
        super.onDestroy();
    }

    private void clearInstance() {
        if (instance == this) {
            instance = null;
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    /**
     * Toggles after a short delay, so the launcher screen is gone and the app
     * with the text field has focus again.
     */
    void toggleSoon() {
        new Handler(Looper.getMainLooper()).postDelayed(this::toggle, 250);
    }

    /** Switches Hide Keyboard on, or back to the keyboard used before. */
    boolean toggle() {
        // Same form as InputMethodInfo.getId().
        String hideId = new ComponentName(this, HideKeyboardService.class).flattenToShortString();
        String currentId = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SoftKeyboardController controller = getSoftKeyboardController();

        if (!sameIme(currentId, hideId)) {
            if (currentId != null) {
                prefs.edit().putString(KEY_PREVIOUS, currentId).apply();
            }
            HideKeyboardService.requestShowOnStart();
            return controller.switchToInputMethod(hideId);
        }

        HideKeyboardService ime = HideKeyboardService.get();
        if (ime != null) {
            ime.showThen(this::switchBack);
            return true;
        }
        return switchBack();
    }

    private boolean switchBack() {
        String hideId = new ComponentName(this, HideKeyboardService.class).flattenToShortString();
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        SoftKeyboardController controller = getSoftKeyboardController();

        // Ids are passed verbatim: the system matches InputMethodInfo.getId() exactly
        // and checks that the target is enabled (false means it is not).
        String saved = prefs.getString(KEY_PREVIOUS, null);
        if (saved != null && controller.switchToInputMethod(saved)) {
            return true;
        }
        List<InputMethodInfo> enabled =
                ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                        .getEnabledInputMethodList();
        for (String pkg : FALLBACK_PACKAGES) {
            String id = firstEnabled(enabled, pkg, hideId);
            if (id != null && controller.switchToInputMethod(id)) {
                return true;
            }
        }
        String any = firstEnabled(enabled, null, hideId);
        return any != null && controller.switchToInputMethod(any);
    }

    private static boolean sameIme(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        ComponentName ca = ComponentName.unflattenFromString(a);
        ComponentName cb = ComponentName.unflattenFromString(b);
        return ca != null && ca.equals(cb);
    }

    /** First enabled IME of {@code pkg} (any if null), skipping voice-only ones. */
    private static String firstEnabled(List<InputMethodInfo> enabled, String pkg, String exceptId) {
        for (InputMethodInfo info : enabled) {
            if (sameIme(info.getId(), exceptId) || isAuxiliaryOnly(info)) {
                continue;
            }
            if (pkg == null || pkg.equals(info.getPackageName())) {
                return info.getId();
            }
        }
        return null;
    }

    private static boolean isAuxiliaryOnly(InputMethodInfo info) {
        int count = info.getSubtypeCount();
        if (count == 0) {
            return false;
        }
        for (int i = 0; i < count; i++) {
            InputMethodSubtype subtype = info.getSubtypeAt(i);
            if (!subtype.isAuxiliary()) {
                return false;
            }
        }
        return true;
    }
}
