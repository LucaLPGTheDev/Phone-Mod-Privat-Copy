# PhoneMod

Fabric mod for Minecraft 1.21.11 (Java 21).

## Phone and player visuals

- Animated HUD phone; rebindable **Open Phone** key in **PhoneControls** (default P).
- Phone clock supports IANA time zones and 12/24-hour display.
- Reusable circular Minecraft skin portraits with UUID skin cache and online/offline dot.
- Discord-style speaking ring support: bright green ring, soft glow, fade envelope, per-UUID state, RMS threshold and muted suppression.

## Speaking integration API

Audio capture and decoded remote call audio should pass mono PCM buffers to:

`PhoneSpeakingTracker.onAudioBuffer(playerUuid, samples, isMuted)`

Call `PhoneSpeakingTracker.setMuted(uuid, true)` immediately when mute is enabled and set it false on unmute. Each client tick updates the fade envelope. Any call UI draws the shared avatar with:

`PhoneAvatarRenderer.drawHeadCircle(ctx, uuid, centerX, centerY, diameter, PhoneSpeakingTracker.alpha(uuid))`

The tracker uses RMS > 0.02 for two consecutive buffers, holds speaking for 250ms, fades in over 100ms and fades out over 200ms. Mute forces alpha to zero.

## Build

Use JDK 21 and Gradle 8.14 or newer; run `gradle build`. Output is in `build/libs/`.

## Scope

The audio-to-tracker API and reusable ring rendering are implemented. The repository does not yet contain a live call audio capture/CallAudioFrame transport pipeline or completed call UI screens, so those components must call the provided API before rings can reflect real participants.
