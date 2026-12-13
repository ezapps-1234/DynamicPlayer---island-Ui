package com.ezapps.dp;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity {
    private Prefs prefs;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(14, 14, 18));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        TextView title = text(getString(R.string.app_name), 26, true);
        root.addView(title);
        status = text("", 14, false);
        status.setTextColor(Color.rgb(170, 175, 190));
        root.addView(status);

        root.addView(header(getString(R.string.section_permissions)));
        root.addView(button(getString(R.string.btn_overlay), v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        }));
        root.addView(button(getString(R.string.btn_notification_access), v ->
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        root.addView(button(getString(R.string.btn_accessibility), v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        TextView a11yNote = text(getString(R.string.accessibility_note), 13, false);
        a11yNote.setTextColor(Color.rgb(150, 155, 170));
        root.addView(a11yNote);
        root.addView(button(getString(R.string.btn_start), v -> {
            if (!Settings.canDrawOverlays(this) && !isAccessibilityEnabled()) {
                status.setText(R.string.msg_need_permission);
                return;
            }
            Intent i = new Intent(this, IslandService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
            else startService(i);
            refreshStatus();
        }));
        root.addView(button(getString(R.string.btn_stop), v -> {
            stopService(new Intent(this, IslandService.class));
            refreshStatus();
        }));

        root.addView(header(getString(R.string.section_island_style)));
        root.addView(choiceRow(new String[]{getString(R.string.island_black), getString(R.string.island_transparent)}, Prefs.ISLAND_STYLE, 0));
        root.addView(header(getString(R.string.section_expanded_style)));
        root.addView(choiceRow(new String[]{getString(R.string.expanded_glass), getString(R.string.expanded_black)}, Prefs.EXPANDED_STYLE, 0));
        root.addView(header(getString(R.string.section_animation)));
        root.addView(choiceRow(new String[]{getString(R.string.anim_instant), getString(R.string.anim_iphone)}, Prefs.ANIM, 1));

        root.addView(header(getString(R.string.section_island_position)));
        root.addView(slider(getString(R.string.offset_x), Prefs.OFFSET_X, -120, 120, 0, "dp"));
        root.addView(slider(getString(R.string.offset_y_statusbar), Prefs.OFFSET_Y, -80, 120, 10, "dp"));

        root.addView(header(getString(R.string.section_expanded_position)));
        TextView expNote = text(getString(R.string.expanded_position_note), 13, false);
        expNote.setTextColor(Color.rgb(150, 155, 170));
        root.addView(expNote);
        root.addView(slider(getString(R.string.offset_horizontal), Prefs.EXPANDED_OFFSET_X, -160, 160, 0, "dp"));
        root.addView(slider(getString(R.string.offset_vertical), Prefs.EXPANDED_OFFSET_Y, -80, 200, 0, "dp"));

        root.addView(header(getString(R.string.section_island_shape)));
        root.addView(slider(getString(R.string.shape_width), Prefs.ISLAND_W, 80, 220, 126, "dp"));
        root.addView(slider(getString(R.string.shape_height), Prefs.ISLAND_H, 28, 60, 37, "dp"));
        root.addView(slider(getString(R.string.shape_corner), Prefs.CORNER, 6, 30, 19, "dp"));

        TextView note = text(getString(R.string.usage_note), 13, false);
        note.setTextColor(Color.rgb(150, 155, 170));
        root.addView(note);

        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private void refreshStatus() {
        boolean overlay = Settings.canDrawOverlays(this);
        boolean notif = isNotifEnabled();
        boolean a11y = isAccessibilityEnabled();
        boolean running = IslandService.instance != null;
        status.setText(getString(R.string.status_overlay,
                        getString(overlay ? R.string.status_granted : R.string.status_not_granted))
                + " / " + getString(R.string.status_notification,
                        getString(notif ? R.string.status_granted : R.string.status_not_granted))
                + " / " + getString(R.string.status_accessibility,
                        getString(a11y ? R.string.status_enabled : R.string.status_disabled))
                + " / " + getString(R.string.status_island,
                        getString(running ? R.string.status_showing : R.string.status_stopped)));
    }

    private boolean isNotifEnabled() {
        String flat = Settings.Secure.getString(getContentResolver(),
                "enabled_notification_listeners");
        if (TextUtils.isEmpty(flat)) return false;
        String me = new ComponentName(this, NotifListener.class).flattenToString();
        for (String s : flat.split(":")) {
            if (s.equals(me) || s.startsWith(getPackageName() + "/")) return true;
        }
        return false;
    }

    private boolean isAccessibilityEnabled() {
        if (IslandAccessibilityService.instance != null) return true;
        String flat = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (TextUtils.isEmpty(flat)) return false;
        String me = new ComponentName(this, IslandAccessibilityService.class).flattenToString();
        for (String s : flat.split(":")) {
            if (s.equalsIgnoreCase(me)) return true;
        }
        return false;
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private TextView header(String s) {
        TextView t = text(s, 17, true);
        t.setPadding(0, dp(22), 0, dp(6));
        return t;
    }

    private Button button(String s, android.view.View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout choiceRow(String[] labels, String key, int def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button[] btns = new Button[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setAllCaps(false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = dp(6);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                prefs.put(key, idx);
                paintChoices(btns, key, def);
                notifyService();
            });
            btns[i] = b;
            row.addView(b);
        }
        paintChoices(btns, key, def);
        return row;
    }

    private void paintChoices(Button[] btns, String key, int def) {
        int cur = prefs.get(key, def);
        for (int i = 0; i < btns.length; i++) {
            btns[i].setBackgroundColor(i == cur
                    ? Color.rgb(30, 140, 80) : Color.rgb(44, 46, 56));
            btns[i].setTextColor(Color.WHITE);
        }
    }

    private LinearLayout slider(String label, String key, int min, int max, int def, String unit) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView t = text("", 14, false);
        box.addView(t);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(prefs.get(key, def) - min);
        t.setText(label + ": " + prefs.get(key, def) + unit);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int prog, boolean fromUser) {
                int v = prog + min;
                t.setText(label + ": " + v + unit);
                prefs.put(key, v);
                notifyService();
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(sb);
        return box;
    }

    private void notifyService() {
        IslandService s = IslandService.instance;
        if (s != null) s.refreshLayout();
    }
}
