package dev.local.hidekeyboard;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.inputmethod.InputMethodManager;

/**
 * Transparent screen that opens the system keyboard picker. Android shows the
 * picker only for the window that has focus, and reports focus to the system
 * after this window hears of it. So the picker call waits a short time after
 * focus, and the screen closes when the picker is gone or did not open.
 */
public final class PickerActivity extends Activity {

    private static final long PICKER_DELAY_MS = 300;
    private static final long PICKER_CHECK_MS = 1500;
    private static final long MAX_LIFETIME_MS = 15000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean pickerRequested;
    private boolean pickerOpened;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        handler.postDelayed(this::finish, MAX_LIFETIME_MS);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) {
            if (pickerRequested) {
                pickerOpened = true;   // The picker took focus.
            }
            return;
        }
        if (!pickerRequested) {
            pickerRequested = true;
            handler.postDelayed(this::showPicker, PICKER_DELAY_MS);
        } else if (pickerOpened) {
            finish();                  // Focus came back: the picker closed.
        }
    }

    private void showPicker() {
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                .showInputMethodPicker();
        handler.postDelayed(() -> {
            if (!pickerOpened) {
                finish();              // The system ignored the request.
            }
        }, PICKER_CHECK_MS);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Never trap touches behind the transparent screen.
        finish();
        return true;
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
