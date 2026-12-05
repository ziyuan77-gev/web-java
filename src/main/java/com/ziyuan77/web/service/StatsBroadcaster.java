package com.ziyuan77.web.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.ziyuan77.web.ws.GameWebSocketHandler;
import com.ziyuan77.web.ws.SocketHub;

/**
 * Pushes {@code system_stats_update} frames to the connected administrators.
 *
 * <p>The Flask version started an endless background task for every admin
 * connection; here a single scheduler feeds all admin tabs and honours the
 * interval selected in the UI ({@code update_interval}).</p>
 */
@Service
public class StatsBroadcaster {

    private final SocketHub hub;
    private final SystemMonitorService systemMonitor;
    private final GameWebSocketHandler handler;

    private volatile long lastPush;

    public StatsBroadcaster(SocketHub hub, SystemMonitorService systemMonitor,
                            GameWebSocketHandler handler) {
        this.hub = hub;
        this.systemMonitor = systemMonitor;
        this.handler = handler;
    }

    @Scheduled(fixedRate = 1000)
    public void tick() {
        if (!hub.hasAdmins()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastPush < handler.getStatsInterval()) {
            return;
        }
        lastPush = now;
        hub.toAdmins("system_stats_update", systemMonitor.snapshot());
    }

    /** Immediately pushes a snapshot (used by the REST endpoint). */
    public void pushNow() {
        lastPush = System.currentTimeMillis();
        hub.toAdmins("system_stats_update", systemMonitor.snapshot());
    }
}
