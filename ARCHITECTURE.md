# Architecture

The picture stays on the existing camera: y is up, and the ground is x/z. Flight physics lives in `io.github.ibadullahhasan.yard.physics` and uses east, north, and up. `DroneState.toCamera()` and `Simulator.adoptCamera` are the only axis conversion.

## Stick path

`StickFrame` still normalizes the remote. `Controls.command` is still the blend. `YardViewModel.frame` reads that blend, steps `Simulator`, and writes an `AircraftState` for the picture. Gimbal rate stays on `Aircraft.shape` and `Aircraft.GIMBAL_RATE_DEG`. The DUML codec, USB session, and stick parser are unchanged.

## Physics

`Simulator` integrates at a fixed 2 ms. `PhysicsParams` holds one preset (`Sport`, `Normal`, `Cine`, or `ATTI`) plus overrides. `ParamCatalog` is the metadata the settings rows are built from. The core has no `android.*` imports.

`ATTI` is a physics preset. The remote Sport/Normal/Cine switch updates that preset only when the preset is not `ATTI`, so a button frame cannot clear `ATTI`.

## Settings

`PhysicsSettings` is drawn inside the existing `SettingsSidebar`, under joystick logic. It does not replace Settings and it is not a second panel. Preset, unlock, and per-parameter overrides are stored in the same `yard` preferences as the joystick map.

Return-to-home is not part of the physics step. The view model points the stick vector at the home point, then descends when the aircraft is close and slow.
