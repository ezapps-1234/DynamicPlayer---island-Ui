package com.ezapps.dp;

import android.animation.ValueAnimator;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;

import java.io.InputStream;
import java.util.List;

public class IslandService extends Service implements IslandView.Actions {
    public static IslandService instance;

    private WindowManager wm;
    /** 現在view/catcherを追加しているWindowManager（ユーザー補助有効時はそちらのもの） */
    private WindowManager activeWm;
    private int activeType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
    private IslandView view;
    private View catcher;
    private WindowManager.LayoutParams params;
    private Prefs prefs;
    private AudioManager audio;
    private MediaSessionManager msm;
    private MediaController controller;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ValueAnimator animator;
    private boolean hidden = false;
    private String artKey = "";

    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { updateMedia(); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { updateMedia(); }
        @Override public void onSessionDestroyed() { refreshSessions(); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsListener =
            controllers -> pickController(controllers);

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (view != null && view.expanded && view.hasMedia) {
                view.positionMs = currentPosition();
                view.volumeFrac = volumeFrac();
                view.invalidate();
                handler.postDelayed(this, 500);
            }
        }
    };

    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateVisibility(); }
    };

    private final ComponentCallbacks2 configCallbacks = new ComponentCallbacks2() {
        @Override public void onConfigurationChanged(Configuration c) { updateVisibility(); refreshLayout(); }
        @Override public void onLowMemory() { }
        @Override public void onTrimMemory(int level) { }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        instance = this;
        prefs = new Prefs(this);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        startForegroundNotification();

        view = new IslandView(this);
        view.prefs = prefs;
        view.actions = this;
        view.volumeFrac = volumeFrac();

        params = new WindowManager.LayoutParams(
                view.collapsedW(), view.collapsedH(),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        // ステータスバー/カットアウト領域まで島を入れられるようにする
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            params.setFitInsetsTypes(0); // システムバーinsetで押し出されない
        }
        applyOffsets();
        updateTouchPad();
        params.height = view.currentH() + view.touchPadPx;
        if (!attachView()) {
            stopSelf();
            return;
        }

        msm = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener,
                    new ComponentName(this, NotifListener.class), handler);
        } catch (Exception ignored) { }
        refreshSessions();

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screenReceiver, f);
        registerComponentCallbacks(configCallbacks);
        updateVisibility();
    }

    /**
     * 島ウィンドウを追加する。ユーザー補助が有効なら
     * TYPE_ACCESSIBILITY_OVERLAY（ステータスバーより上位レイヤーで、
     * 重なってもタップを受けられる）を使い、無効/失敗時は従来の
     * TYPE_APPLICATION_OVERLAY にフォールバックする。
     */
    private boolean attachView() {
        IslandAccessibilityService a11y = IslandAccessibilityService.instance;
        if (a11y != null) {
            try {
                WindowManager awm = (WindowManager) a11y.getSystemService(WINDOW_SERVICE);
                params.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
                awm.addView(view, params);
                activeWm = awm;
                activeType = params.type;
                return true;
            } catch (Exception ignored) {
                // フォールバックへ
            }
        }
        try {
            params.type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
            wm.addView(view, params);
            activeWm = wm;
            activeType = params.type;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** ユーザー補助の有効/無効が変わったら、島を適切なレイヤーへ付け直す */
    public void onAccessibilityChanged() {
        handler.post(() -> {
            if (view == null) return;
            boolean wantA11y = IslandAccessibilityService.instance != null;
            boolean isA11y = activeType == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
            if (wantA11y == isA11y) return;
            boolean wasExpanded = view.expanded;
            removeCatcher();
            try { activeWm.removeView(view); } catch (Exception ignored) { }
            if (!attachView()) { stopSelf(); return; }
            refreshLayout();
            updateVisibility();
            if (wasExpanded && !hidden) addCatcher();
        });
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override public void onDestroy() {
        instance = null;
        handler.removeCallbacks(ticker);
        if (animator != null) animator.cancel();
        try { unregisterReceiver(screenReceiver); } catch (Exception ignored) { }
        unregisterComponentCallbacks(configCallbacks);
        if (msm != null) {
            try { msm.removeOnActiveSessionsChangedListener(sessionsListener); } catch (Exception ignored) { }
        }
        if (controller != null) controller.unregisterCallback(cb);
        removeCatcher();
        if (view != null) { try { activeWm.removeView(view); } catch (Exception ignored) { } }
        super.onDestroy();
    }

    private void startForegroundNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    "island", getString(R.string.app_name), NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, "island")
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notification_text))
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
    }

    // ---- media ----
    public void refreshSessions() {
        if (msm == null) return;
        try {
            List<MediaController> list = msm.getActiveSessions(
                    new ComponentName(this, NotifListener.class));
            pickController(list);
        } catch (SecurityException e) {
            pickController(null); // 通知アクセス未許可
        }
    }

    private void pickController(List<MediaController> list) {
        MediaController best = null;
        if (list != null) {
            for (MediaController c : list) {
                PlaybackState s = c.getPlaybackState();
                if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { best = c; break; }
                if (best == null && c.getMetadata() != null) best = c;
            }
        }
        if (best != controller) {
            if (controller != null) controller.unregisterCallback(cb);
            controller = best;
            artKey = "";
            if (controller != null) controller.registerCallback(cb, handler);
        }
        updateMedia();
    }

    private void updateMedia() {
        if (view == null) return;
        if (controller == null || controller.getMetadata() == null) {
            view.hasMedia = false;
            view.playing = false;
            view.art = null;
            artKey = "";
            view.invalidate();
            return;
        }
        MediaMetadata m = controller.getMetadata();
        PlaybackState s = controller.getPlaybackState();
        view.hasMedia = true;
        view.playing = s != null && s.getState() == PlaybackState.STATE_PLAYING;
        String t = m.getString(MediaMetadata.METADATA_KEY_TITLE);
        if (t == null) t = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        view.title = t == null ? "" : t;
        String ar = m.getString(MediaMetadata.METADATA_KEY_ARTIST);
        if (ar == null) ar = m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        if (ar == null) ar = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        view.artist = ar == null ? "" : ar;
        view.durationMs = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        view.positionMs = currentPosition();
        view.volumeFrac = volumeFrac();

        Bitmap bmp = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (bmp == null) bmp = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (bmp == null) bmp = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (bmp != null) {
            view.art = bmp;
            artKey = "bmp:" + view.title;
        } else {
            String uri = m.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI);
            if (uri == null) uri = m.getString(MediaMetadata.METADATA_KEY_ART_URI);
            if (uri == null) uri = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);
            if (uri != null && !uri.equals(artKey)) {
                artKey = uri;
                loadArt(uri);
            } else if (uri == null) {
                view.art = null; artKey = "";
            }
        }
        view.invalidate();
    }

    private void loadArt(final String uri) {
        new Thread(() -> {
            try (InputStream in = getContentResolver().openInputStream(Uri.parse(uri))) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 2;
                final Bitmap bmp = BitmapFactory.decodeStream(in, null, o);
                handler.post(() -> {
                    if (bmp != null && uri.equals(artKey) && view != null) {
                        view.art = bmp;
                        view.invalidate();
                    }
                });
            } catch (Exception ignored) { }
        }).start();
    }

    private long currentPosition() {
        if (controller == null) return 0;
        PlaybackState s = controller.getPlaybackState();
        if (s == null) return 0;
        long pos = s.getPosition();
        if (s.getState() == PlaybackState.STATE_PLAYING) {
            pos += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime())
                    * s.getPlaybackSpeed());
        }
        if (view != null && view.durationMs > 0) pos = Math.min(pos, view.durationMs);
        return Math.max(0, pos);
    }

    private float volumeFrac() {
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        return max > 0 ? (float) cur / max : 0f;
    }

    // ---- layout / visibility ----
    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    /**
     * 島の位置と展開カードの位置を progress で補間する。
     * 展開カードの目標位置 = 島の位置 + 展開UIオフセット（設定で独立に調整可能。
     * パンチホール回避などに使う）。デフォルト（オフセット0）では従来通り、
     * 島がステータスバー内にあってもカード上端は画面内6dpまで下りてくる。
     * 最終位置はカードの大部分（65%以上）が画面内に残る範囲で緩くクランプする。
     */
    private void applyOffsets() {
        int islandX = Math.round(dp(prefs.offsetX()));
        int islandY = Math.round(dp(prefs.offsetY()));
        float p = view == null ? 0f : Math.max(0f, view.progress);
        if (p <= 0f) {
            params.x = islandX;
            params.y = islandY;
            return;
        }
        int targetX = islandX + Math.round(dp(prefs.expandedOffsetX()));
        // 基準は従来の展開位置（上端6dpより上には行かない）。そこへオフセットを加算するので、
        // マイナス指定で意図的にステータスバー側へ寄せることもできる
        int targetY = Math.max(islandY, Math.round(dp(6)))
                + Math.round(dp(prefs.expandedOffsetY()));
        // 緩いクランプ: カードの65%以上が画面内に残る範囲
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        int cardW = view.expandedW(), cardH = view.expandedH();
        int left = (dm.widthPixels - cardW) / 2 + targetX;
        int minLeft = -Math.round(cardW * 0.35f);
        int maxLeft = dm.widthPixels - Math.round(cardW * 0.65f);
        left = Math.max(minLeft, Math.min(maxLeft, left));
        targetX = left - (dm.widthPixels - cardW) / 2;
        int minTop = -Math.round(cardH * 0.35f);
        int maxTop = dm.heightPixels - Math.round(cardH * 0.65f);
        targetY = Math.max(minTop, Math.min(maxTop, targetY));
        // 島位置→カード目標位置へ補間（収縮時は逆再生で島へ戻る）
        params.x = Math.round(islandX + (targetX - islandX) * p);
        params.y = Math.round(islandY + (targetY - islandY) * p);
    }

    private int statusBarHeightPx() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : Math.round(dp(24));
    }

    /**
     * 島下部の透明タッチ判定の高さを決める。島がステータスバー内にある場合でも
     * 判定の下端がステータスバー下端+12dpまで届くように伸ばす（最低14dp）。
     * 展開するにつれて0に縮む。
     */
    private void updateTouchPad() {
        if (view == null) return;
        float remain = 1f - Math.min(1f, view.progress);
        int visualBottom = params.y + view.currentH();
        int targetBottom = statusBarHeightPx() + Math.round(dp(12));
        int need = Math.max(Math.round(dp(14)), targetBottom - visualBottom);
        need = Math.min(need, Math.round(dp(90)));
        view.touchPadPx = Math.round(need * remain);
    }

    public void refreshLayout() {
        if (view == null) return;
        applyOffsets();
        updateTouchPad();
        params.width = view.currentW();
        params.height = view.currentH() + view.touchPadPx;
        try { activeWm.updateViewLayout(view, params); } catch (Exception ignored) { }
        view.invalidate();
    }

    private void updateVisibility() {
        if (view == null) return;
        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        KeyguardManager kg = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        boolean locked = kg != null && kg.isKeyguardLocked();
        boolean shouldHide = landscape || locked;
        if (shouldHide != hidden) {
            hidden = shouldHide;
            view.setVisibility(hidden ? View.GONE : View.VISIBLE);
            if (hidden && view.expanded) collapse(false);
            if (hidden) removeCatcher();
        }
    }

    private void addCatcher() {
        if (catcher != null) return;
        catcher = new View(this);
        catcher.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) collapse(true);
            return true;
        });
        WindowManager.LayoutParams cp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                activeType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        try { activeWm.addView(catcher, cp); } catch (Exception ignored) { catcher = null; }
        // 島を最前面へ
        try { activeWm.removeView(view); activeWm.addView(view, params); } catch (Exception ignored) { }
    }

    private void removeCatcher() {
        if (catcher != null) {
            try { activeWm.removeView(catcher); } catch (Exception ignored) { }
            catcher = null;
        }
    }

    private void expand() {
        if (hidden || view.expanded) return;
        view.expanded = true;
        refreshSessions();
        view.positionMs = currentPosition();
        view.volumeFrac = volumeFrac();
        addCatcher();
        animateTo(1f);
        handler.removeCallbacks(ticker);
        handler.postDelayed(ticker, 500);
    }

    private void collapse(boolean animate) {
        if (!view.expanded) { removeCatcher(); return; }
        view.expanded = false;
        handler.removeCallbacks(ticker);
        removeCatcher();
        if (animate) animateTo(0f);
        else {
            if (animator != null) animator.cancel();
            view.progress = 0f;
            refreshLayout();
        }
    }

    private void animateTo(float target) {
        if (animator != null) animator.cancel();
        if (prefs.anim() == 0) { // パッと出る
            view.progress = target;
            refreshLayout();
            return;
        }
        animator = ValueAnimator.ofFloat(view.progress, target);
        animator.setDuration(430);
        animator.setInterpolator(new OvershootInterpolator(1.1f));
        animator.addUpdateListener(a -> {
            view.progress = Math.max(0f, Math.min(1.06f, (Float) a.getAnimatedValue()));
            params.width = view.currentW();
            applyOffsets();
            updateTouchPad();
            params.height = view.currentH() + view.touchPadPx;
            try { activeWm.updateViewLayout(view, params); } catch (Exception ignored) { }
            view.invalidate();
        });
        animator.start();
    }

    // ---- actions ----
    @Override public void onTapIsland() { expand(); }
    @Override public void onSwipeUpClose() { collapse(true); }
    @Override public void onTapCardEmpty() { collapse(true); }

    @Override public void onPlayPause() {
        if (controller == null) return;
        if (view.playing) controller.getTransportControls().pause();
        else controller.getTransportControls().play();
    }
    @Override public void onPrev() {
        if (controller != null) controller.getTransportControls().skipToPrevious();
    }
    @Override public void onNext() {
        if (controller != null) controller.getTransportControls().skipToNext();
    }
    @Override public void onSeek(float fraction) {
        if (controller != null && view.durationMs > 0) {
            controller.getTransportControls().seekTo((long) (fraction * view.durationMs));
            view.positionMs = (long) (fraction * view.durationMs);
            view.invalidate();
        }
    }
    @Override public void onVolume(float fraction) {
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        audio.setStreamVolume(AudioManager.STREAM_MUSIC,
                Math.round(fraction * max), 0);
        view.volumeFrac = volumeFrac();
        view.invalidate();
    }
    @Override public void onJacketTap() {
        if (controller == null) return;
        openApp(controller.getPackageName());
        collapse(true);
    }
    @Override public void onSpotifyTap() {
        if (!openApp("com.spotify.music")) {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=com.spotify.music"));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception e) {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(
                        "https://play.google.com/store/apps/details?id=com.spotify.music"));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            }
        }
        collapse(true);
    }

    private boolean openApp(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) return false;
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        return true;
    }

    public static boolean canDraw(Context c) {
        return Settings.canDrawOverlays(c);
    }
}
