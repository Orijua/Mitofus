package com.orijua.mitofus.feature.notification;

import com.orijua.mitofus.feature.notification.client.NoticeSettings;

/**
 * The windows waiting on this client. Filled by the network handler, drawn by the HUD layer; both run
 * on the client main thread. Holds no Minecraft client classes, so common code can reference it safely.
 */
public final class ClientNotifications {
    public static final NotificationQueue QUEUE = new NotificationQueue();
    /** The final class reveal waiting to play (it waits for menus to close); null when there is none. */
    public static SystemNotification pendingReveal;

    private ClientNotifications() {
    }

    /** From the network: the final class reveal waits apart, every other window joins the queue (a danger notice only if wanted). */
    public static void receive(SystemNotification notification) {
        receive(notification, NoticeSettings.dangerNotice());
    }

    static void receive(SystemNotification notification, boolean dangerNotice) {
        if (notification.kind().danger() && !dangerNotice) {
            return;
        }
        if (notification.kind() == SystemNotification.Kind.FINAL_CLASS) {
            pendingReveal = notification;
        } else {
            QUEUE.push(notification);
        }
    }

    /** Leaving a world: nothing old shows up in the next one. */
    public static void clear() {
        QUEUE.clear();
        pendingReveal = null;
    }
}
