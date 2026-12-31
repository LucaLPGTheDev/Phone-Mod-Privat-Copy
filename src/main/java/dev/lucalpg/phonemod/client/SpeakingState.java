package dev.lucalpg.phonemod.client;

import java.util.UUID;

/** Mutable per-participant speaking envelope, owned by the client speaking tracker. */
public final class SpeakingState {
    public static final float RMS_THRESHOLD = 0.02F;
    public static final long HOLD_MILLIS = 250L;
    private static final long FADE_IN_MILLIS = 100L;
    private static final long FADE_OUT_MILLIS = 200L;

    private final UUID playerId;
    private int consecutiveLoudBuffers;
    private long lastLoudMillis;
    private long lastUpdateMillis;
    private float alpha;
    private float volume;
    private boolean muted;

    SpeakingState(UUID playerId, long now) {
        this.playerId = playerId;
        this.lastUpdateMillis = now;
    }

    void accept(float rms, boolean isMuted, long now) {
        muted = isMuted;
        volume = Math.max(0.0F, Math.min(1.0F, rms));
        if (muted) {
            consecutiveLoudBuffers = 0;
            lastLoudMillis = 0L;
            return;
        }
        if (rms > RMS_THRESHOLD) {
            consecutiveLoudBuffers++;
            if (consecutiveLoudBuffers >= 2) lastLoudMillis = now;
        } else {
            consecutiveLoudBuffers = 0;
        }
    }

    void setMuted(boolean value) {
        muted = value;
        if (value) {
            consecutiveLoudBuffers = 0;
            lastLoudMillis = 0L;
            alpha = 0.0F;
        }
    }

    void tick(long now) {
        long elapsed = Math.max(1L, now - lastUpdateMillis);
        lastUpdateMillis = now;
        boolean active = !muted && lastLoudMillis > 0L && now - lastLoudMillis <= HOLD_MILLIS;
        float target = active ? 1.0F : 0.0F;
        float step = elapsed / (active ? (float) FADE_IN_MILLIS : (float) FADE_OUT_MILLIS);
        if (active) alpha = Math.min(1.0F, alpha + step);
        else alpha = Math.max(0.0F, alpha - step);
        if (muted) alpha = 0.0F;
    }

    public UUID playerId() { return playerId; }
    public float alpha() { return muted ? 0.0F : alpha; }
    public float volume() { return volume; }
    public boolean isMuted() { return muted; }
}
