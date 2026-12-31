package dev.lucalpg.phonemod.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared client-side speaking state. Audio capture and decoded CallAudioFrame
 * handlers should submit their PCM samples here; call UIs read alpha(uuid).
 */
public final class PhoneSpeakingTracker {
    private static final Map<UUID, SpeakingState> STATES = new ConcurrentHashMap<>();
    private PhoneSpeakingTracker() {}

    public static void onAudioBuffer(UUID playerId, float[] monoSamples, boolean muted) {
        if (playerId == null || monoSamples == null || monoSamples.length == 0) return;
        double sumSquares = 0.0;
        for (float sample : monoSamples) sumSquares += sample * sample;
        float rms = (float) Math.sqrt(sumSquares / monoSamples.length);
        long now = System.currentTimeMillis();
        STATES.compute(playerId, (id, state) -> {
            if (state == null) state = new SpeakingState(id, now);
            state.accept(rms, muted, now);
            return state;
        });
    }

    /** Call immediately when a participant is muted/unmuted; mute suppresses the ring. */
    public static void setMuted(UUID playerId, boolean muted) {
        if (playerId == null) return;
        long now = System.currentTimeMillis();
        STATES.compute(playerId, (id, state) -> {
            if (state == null) state = new SpeakingState(id, now);
            state.setMuted(muted);
            return state;
        });
    }

    /** Called once per client tick to update fade envelopes. */
    public static void tick() {
        long now = System.currentTimeMillis();
        STATES.values().forEach(state -> state.tick(now));
    }

    public static float alpha(UUID playerId) {
        SpeakingState state = playerId == null ? null : STATES.get(playerId);
        return state == null ? 0.0F : state.alpha();
    }

    public static SpeakingState get(UUID playerId) {
        return playerId == null ? null : STATES.get(playerId);
    }

    public static Map<UUID, SpeakingState> states() {
        return Map.copyOf(STATES);
    }

    public static void clear() {
        STATES.clear();
    }
}
