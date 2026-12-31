# PhoneMod

PhoneMod is a Fabric client + server mod for Minecraft 1.21.11 (Java 21).

## Current implementation

- A dedicated Controls category named **PhoneControls**.
- A rebindable **Open Phone** keybind, default **P**.
- A client-side animated phone HUD visual.
- The phone is not an item and does not modify inventory or hand slots.
- The HUD overlay does not open a blocking Minecraft screen, so normal movement and combat input remain available.

## Build

Install JDK 21 and Gradle 8.14 or newer, then run:

```sh
gradle build
```

The remapped mod jar is created in `build/libs/`.

## Planned implementation stages

The current commit is the foundation, not the complete feature set from the design brief. Persistent server-side identities/friends, chat delivery and receipts, third-person phone rendering, and voice/video calls are not implemented yet. They will be added in separate tested stages rather than represented as working when they are not.
