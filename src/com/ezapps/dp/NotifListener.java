package com.ezapps.dp;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** 通知アクセス許可の受け皿。MediaSessionManager.getActiveSessions() に
 *  このコンポーネント名を渡すことで全アプリの再生セッションを読める。 */
public class NotifListener extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn) { }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) { }
    @Override public void onListenerConnected() {
        IslandService s = IslandService.instance;
        if (s != null) s.refreshSessions();
    }
}
