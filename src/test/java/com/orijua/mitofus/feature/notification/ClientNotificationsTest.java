package com.orijua.mitofus.feature.notification;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientNotificationsTest {
    private static SystemNotification of(SystemNotification.Kind kind) {
        return new SystemNotification(kind, List.of(Component.literal("line")));
    }

    @AfterEach
    void clear() {
        ClientNotifications.clear();
    }

    /** Turned off, the window never joins the queue; its sound plays with the window, so it is silent too. */
    @Test
    void theSettingDropsOnlyTheDangerNotices() {
        ClientNotifications.receive(of(SystemNotification.Kind.DANGEROUS_LAND), false);
        ClientNotifications.receive(of(SystemNotification.Kind.VERY_DANGEROUS_LAND), false);
        assertEquals(0, ClientNotifications.QUEUE.size());
        ClientNotifications.receive(of(SystemNotification.Kind.QUEST), false);
        assertEquals(1, ClientNotifications.QUEUE.size());
        ClientNotifications.receive(of(SystemNotification.Kind.DANGEROUS_LAND), true);
        ClientNotifications.receive(of(SystemNotification.Kind.VERY_DANGEROUS_LAND), true);
        assertEquals(3, ClientNotifications.QUEUE.size());
    }
}
