package dev.local.hidekeyboard;

import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.inputmethod.EditorInfo;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.view.inputmethod.InputMethodManager;

/**
 * An input method that shows only a thin bar. It never reads or writes text.
 * Tap the bar: switch back to the previous keyboard.
 * Long-press the bar: open the system keyboard picker.
 *
 * The bar sits above the navigation bar. If the navigation bar covers it,
 * Android leaves the keyboard window out of the accessibility window list,
 * and accessibility-based dictation apps (for example Wispr Flow) then
 * think that no keyboard is open.
 */
public final class HideKeyboardService extends InputMethodService {

    private static final int BAR_HEIGHT_DP = 20;

    private static final long SHOW_WINDOW_MS = 10000;
    private static final long SWITCH_AFTER_SHOW_MS = 300;

    private static volatile HideKeyboardService instance;
    private static volatile long showUntil;

    private boolean switchPending;   // Main thread only.
    private final Handler handler = new Handler(Looper.getMainLooper());

    /**
     * Opening the toggle app takes focus from the text field and closes the
     * keyboard. Call this before a switch to Hide Keyboard: it opens itself
     * on the next text field it binds to within a few seconds.
     */
    static void requestShowOnStart() {
        showUntil = SystemClock.elapsedRealtime() + SHOW_WINDOW_MS;
    }

    @Override
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        super.onStartInput(attribute, restarting);
        // No text field (for example the home screen): wait for a real one.
        if (attribute == null || attribute.inputType == android.text.InputType.TYPE_NULL) {
            return;
        }
        if (showUntil != 0 && SystemClock.elapsedRealtime() < showUntil) {
            requestShowSelf(0);   // Cleared in onWindowShown, so later starts retry.
        }
    }

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        showUntil = 0;
    }

    /**
     * Opens this keyboard, then runs {@code switchAction}. The system keeps the
     * keyboard open across the switch, so the next keyboard opens in its place.
     */
    void showThen(Runnable switchAction) {
        if (switchPending) {
            return;   // A second tap or toggle before the first switch ran.
        }
        switchPending = true;
        requestShowSelf(0);
        handler.postDelayed(() -> {
            switchPending = false;
            switchAction.run();
        }, SWITCH_AFTER_SHOW_MS);
    }

    /** The running instance while this is the selected keyboard, else null. */
    static HideKeyboardService get() {
        return instance;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacksAndMessages(null);   // Drop a pending switch.
        if (instance == this) {
            instance = null;
        }
        super.onDestroy();
    }

    /** Returns to the previous keyboard, or opens the picker if there is none. */
    void switchBack() {
        if (!switchToPreviousInputMethod()) {
            showPicker();
        }
    }

    @Override
    public View onCreateInputView() {
        final int heightPx = Math.round(
                BAR_HEIGHT_DP * getResources().getDisplayMetrics().density);

        View bar = new View(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                // Fixed height. A plain View takes all offered height.
                setMeasuredDimension(MeasureSpec.getSize(widthSpec), heightPx);
            }
        };
        bar.setBackgroundColor(0xFF202124);
        bar.setContentDescription("Switch back to previous keyboard");
        bar.setOnClickListener(v -> switchBack());
        bar.setOnLongClickListener(v -> {
            showPicker();
            return true;
        });

        // Edge-to-edge IME windows extend behind the navigation bar.
        // Pad the bottom by the system bar height (gesture-nav buttons included) to keep the bar visible.
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF202124);
        root.addView(bar, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int bottom = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? insets.getInsets(WindowInsets.Type.systemBars()
                            | WindowInsets.Type.displayCutout()).bottom
                    : insets.getSystemWindowInsetBottom();
            v.setPadding(0, 0, 0, bottom);
            return insets;
        });
        // Insets are not sent to a view added to an attached window. Ask again.
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                v.requestApplyInsets();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
            }
        });
        return root;
    }

    private void showPicker() {
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showInputMethodPicker();
        }
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        // Stop the landscape full-screen text editor from appearing.
        return false;
    }
}
