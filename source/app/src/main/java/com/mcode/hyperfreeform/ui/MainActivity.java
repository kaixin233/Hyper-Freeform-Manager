package com.mcode.hyperfreeform.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.mcode.hyperfreeform.R;
import com.mcode.hyperfreeform.core.HyperFreeformConfig;

import java.lang.reflect.Method;

/**
 * 主界面
 */
public class MainActivity extends AppCompatActivity {

    private static final String DIAG_COMMAND = "adb logcat -s HyperFreeform";

    private SharedPreferences prefs;
    private MaterialSwitch swForegroundPin;
    private MaterialSwitch swWhitelistMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        prefs = getSharedPreferences(HyperFreeformConfig.PREFS_NAME, MODE_PRIVATE);

        swForegroundPin = findViewById(R.id.sw_foreground_pin);
        swWhitelistMode = findViewById(R.id.sw_whitelist_mode);

        swForegroundPin.setChecked(prefs.getBoolean(HyperFreeformConfig.KEY_ENABLED, true));
        swForegroundPin.setOnCheckedChangeListener((view, checked) ->
                prefs.edit().putBoolean(HyperFreeformConfig.KEY_ENABLED, checked).apply());

        swWhitelistMode.setChecked(prefs.getBoolean(HyperFreeformConfig.KEY_WHITELIST_MODE, false));
        swWhitelistMode.setOnCheckedChangeListener((view, checked) ->
                prefs.edit().putBoolean(HyperFreeformConfig.KEY_WHITELIST_MODE, checked).apply());

        findViewById(R.id.btn_pick_apps).setOnClickListener(view ->
                startActivity(new Intent(this, AppListActivity.class)));
        findViewById(R.id.btn_restart_scope).setOnClickListener(view -> confirmRestart());
        findViewById(R.id.btn_copy_diag).setOnClickListener(view -> copyDiagnostic());
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void updateStatus() {
        String device = Build.MANUFACTURER + " " + Build.MODEL;
        String system = "Android " + Build.VERSION.RELEASE + " (" + Build.DISPLAY + ")";
        String hyperOs = readSystemProperty("ro.mi.os.version.code");
        if (hyperOs == null || hyperOs.isEmpty()) {
            hyperOs = getString(R.string.status_unknown);
        }
        StringBuilder sb = new StringBuilder();
        sb.append(getString(R.string.status_device)).append("：").append(device).append('\n');
        sb.append(getString(R.string.status_system)).append("：").append(system).append('\n');
        sb.append(getString(R.string.status_hyperos)).append("：").append(hyperOs).append('\n');
        sb.append(getString(R.string.status_scope)).append("：")
                .append(getString(R.string.status_scope_value));
        ((android.widget.TextView) findViewById(R.id.tv_status)).setText(sb.toString());
    }

    private String readSystemProperty(String key) {
        try {
            Class<?> clazz = Class.forName("android.os.SystemProperties");
            Method method = clazz.getMethod("get", String.class, String.class);
            Object value = method.invoke(null, key, "");
            return value instanceof String ? (String) value : "";
        } catch (Throwable t) {
            return "";
        }
    }

    private void copyDiagnostic() {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager != null) {
            manager.setPrimaryClip(ClipData.newPlainText("diagnostic", DIAG_COMMAND));
        }
        toast(getString(R.string.toast_copied));
    }

    private void confirmRestart() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_restart_title)
                .setMessage(R.string.dialog_restart_message)
                .setPositiveButton(R.string.dialog_confirm, (dialog, which) -> restartScopes())
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void restartScopes() {
        new Thread(() -> {
            try {
                Process process = new ProcessBuilder("su", "-c", "killall zygote64; killall zygote")
                        .redirectErrorStream(true).start();
                process.waitFor();
                runOnUiThread(() -> toast(getString(R.string.toast_reboot)));
            } catch (Throwable t) {
                runOnUiThread(() -> toast(getString(R.string.toast_reboot_failed, String.valueOf(t))));
            }
        }).start();
    }

    private void toast(String text) {
        android.widget.Toast.makeText(this, text, android.widget.Toast.LENGTH_SHORT).show();
    }
}
