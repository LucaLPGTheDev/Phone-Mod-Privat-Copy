package dev.lucalpg.phonemod.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client view of remote typing state. The networking layer should call setTyping
 * when a server-relayed typing packet arrives and clear it when typing stops.
 */
public final class PhoneTypingState {
    private static final Map<UUID, String> TYPING = new ConcurrentHashMap<>();

    private PhoneTypingState() {}

    public static void setTyping(UUID playerId, String displayName, boolean typing) {
        if (typing) TYPING.put(playerId, displayName);
        else TYPING.remove(playerId);
    }

    public static String firstTypingPlayer() {
        return TYPING.values().stream().findFirst().orElse(null);
    }

    public static void clear() {
        TYPING.clear();
    }
}
