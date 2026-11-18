# Yard

Yard is a practice flight for an Android phone. The aircraft stays powered off. You hold the RC-N1 the way you normally do, and the picture on the phone is the view from the pretend aircraft’s camera.

The left stick climbs, descends, and rotates. The right stick moves forward, back, and sideways. Letting both sticks sit in the middle hovers.

## Cable

Use the USB-C port on the bottom of the remote, the charge port between the sticks.

- A data cable, not a charge-only cable.
- The phone has to be the USB host. If Android only offers charging, add a USB-C OTG adapter on the phone side.
- Leave the short clamp cable unplugged. That cable is the one the usual flying app uses.
- The phone does not charge from the remote while it is the host.

## Build

You need JDK 17 or newer and Android SDK platform 35. Point `ANDROID_HOME` at the SDK.

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The install file is `app/build/outputs/apk/debug/app-debug.apk`.

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The checks on a computer prove the stick messages, the hover math, and the one-second silence rule. They do not prove that your phone can see the remote. That is the list below.

## On the phone

1. Turn the remote on. Leave the aircraft off.
2. Leave the clamp cable unplugged. Plug a data cable into the bottom port.
3. Open Yard and tap Connect. Allow USB access if Android asks.
4. Move a stick. The on-screen stick should move with it, and the line should say Live.
5. If a direction feels backwards, tap Fix sticks and flip that direction.
6. Then fly. Cine, Normal, and Sport change speed. Return home flies back to the pad and comes down. Reset puts you back above the pad.

If the line says Slow, the remote is still flying the aircraft. On-screen sticks take over only after a full second with no messages. Those on-screen sticks rest in the middle, so an unplugged cable hovers.
