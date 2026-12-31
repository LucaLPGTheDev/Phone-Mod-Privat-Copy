# PhoneMod

Fabric mod for Minecraft 1.21.11 (Java 21).

## Phone display and chat design

- Dedicated Controls category **PhoneControls** and rebindable **Open Phone** key (P).
- Animated phone HUD, rendered as a visual overlay rather than an inventory item.
- Chat-style message bubbles with timestamps and no sent/read checkmarks.
- Configurable phone clock time zone and 12-hour AM/PM or 24-hour display.
- Animated three-dot typing indicator. The client typing-state API is ready for server-relayed typing packets.

## Time settings

Use these client commands:

- `/phone timezone Europe/Berlin`
- `/phone timezone America/Toronto`
- `/phone timezone America/Vancouver`
- `/phone timezone America/New_York`
- `/phone timezone America/Los_Angeles`
- `/phone timeformat 12h` (example: 12:00 AM)
- `/phone timeformat 24h` (example: 00:00)

Any valid Java/IANA time-zone ID can be used. The initial setting follows the computer's local time zone.

## Build

Install JDK 21 and Gradle 8.14 or newer, then run `gradle build`. The mod jar is written to `build/libs/`.

## Scope note

This commit adds the phone chat visual and time/typing presentation. Live multiplayer message transport, persistent friend accounts, typing packet synchronization, third-person rendering and voice/video calls still need their networking and service implementations; the typing indicator is not yet driven by remote players until that packet layer is added.
