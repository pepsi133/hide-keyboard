package eu.zeglen.hidekeyboard;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/**
 * Invisible launcher screen: toggles the keyboard, then closes at once.
 *
 * With the "Hide Keyboard toggle" accessibility service on, both directions
 * are silent. Without it, switching back from Hide Keyboard is still silent,
 * and switching to Hide Keyboard opens the system keyboard picker.
 */
public final class ToggleActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ToggleService service = ToggleService.get();
        HideKeyboardService ime = HideKeyboardService.get();
        if (service != null) {
            service.toggleSoon();
        } else if (ToggleService.isEnabled(this)) {
            // Enabled, but the process just started and the service is not bound yet.
            ToggleService.requestToggleOnConnect();
            final Context app = getApplicationContext();
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (ToggleService.takeStalePending()) {
                    Toast.makeText(app, R.string.service_not_ready, Toast.LENGTH_SHORT).show();
                }
            }, 2000);
        } else if (ime != null) {
            ime.showThen(ime::switchBack);
        } else {
            // The picker opens only for the focused window, so use a visible-but-empty screen.
            HideKeyboardService.requestShowOnStart();
            startActivity(new Intent(this, PickerActivity.class));
        }
        finish();
    }
}
