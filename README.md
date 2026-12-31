# PhoneMod

Fabric mod for Minecraft 1.21.11 (Java 21).

## Phone display

- Dedicated **PhoneControls** keybind category; **Open Phone** defaults to P.
- Animated HUD phone with chat-style bubbles and local phone clock.
- No sent/read checkmarks; message timestamps are used instead.
- Time zone and 12/24-hour settings: `/phone timezone Europe/Berlin`, `/phone timeformat 12h`.

## Player avatars

`PhoneAvatarRenderer.drawHeadCircle(DrawContext, UUID, centerX, centerY, diameter)` is the reusable player portrait renderer. It resolves online skins through the network player list, caches skin texture identifiers by UUID for offline display, draws the face and hat UV layers, uses pixel-aligned nearest-size sampling, clips pixels to a circular silhouette, adds a border, and shows green/grey online status. The phone chat header uses this same helper for the local player. The intended sizes for future views are 64px call, 36px chat header/list, and 24px incoming-call pill.

## Build

Install JDK 21 and Gradle 8.14 or newer, then run `gradle build`. The mod jar is written to `build/libs/`.

## Scope

The avatar renderer and local header integration are added here. Full friends/chat/call screens and server-relayed presence/typing are still to be implemented. Avatars for offline friends can only be cached after their skin has been observed while online.
