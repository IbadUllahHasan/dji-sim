# Decisions

## Picture axes stay, physics uses east/north/up

The camera, maps, and home point already use y up and ground x/z. Rewriting that would touch the renderer. The simulator keeps east, north, and up, and a thin adapter copies pose and velocity across. Yaw 0 looks along camera +z, which is north.

## Fixed step and 25 substeps

The integrator uses 2 ms. A 30 Hz frame needs about 17 steps, and the view model allows a 50 ms frame, so the cap is 25. A cap of 5 would drop most of a 30 Hz frame, and the 30 Hz and 120 Hz checks would not agree. Leftover time is discarded only when the cap is hit.

## Published speed is a hard cap

Cine's attitude lag otherwise coasts to about 7.2 m/s on a 6 m/s command. After the velocity update, a positioning mode scales horizontal ground speed back to `vmax`. `ATTI` has no horizontal cap.

## Hold commands skip the stick lag

Stick speed still lags by `tau_cmd`, and stick climb still lags by `tau_vz`. A position hold writes its velocity command immediately. An altitude hold uses a 0.05 s velocity lag. With the stick lags left on the hold path, hover wander sits a little outside the vision box more than 5% of the time. The estimator is still `sigma = accuracy / 2`.

## ATTI is not a remote switch position

`SpeedMode` remains Sport, Normal, and Cine, because that is all the stick frame can say. `PhysicsMode.ATTI` is selected in the sidebar. While it is selected, remote and HUD mode changes do not reload the preset.

## Spawn height

There is still no takeoff. A reset starts at 1.5 m. Switching maps still adopts the existing opening pose.

## Hover check uses twelve minutes, not one minute

The estimator time constant is 4 s, so one 60 s hover has only a handful of independent samples and often misses a literal 95% count. The test pools twelve seeded minutes and requires 95% of samples inside 0.3 m east, 0.3 m north, and 0.1 m up of the latched hold.
