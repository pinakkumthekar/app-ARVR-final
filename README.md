# BrickShip AR (Android)

Native Android Kotlin & Jetpack Compose ARCore flight experience for a procedural brick-built toy spaceship.

## Core Features

- **Interactive 3D Welcome Stage**: OpenGL ES 3.0 procedural brick spaceship preview with touch orbit, pinch-to-zoom, auto-rotate, animated cyan thruster plumes, and hover physics.
- **Launch Marker QR Generator**: Built-in 1200×1200 QR code generator (`LEGO_AIRCRAFT_SPAWN_001`) with one-tap PNG export to `Pictures/BrickShip AR`.
- **ARCore + ML Kit QR Pose Estimation**: Real-time camera frame QR decoding and 8×8 homography 3D pose estimation refined with ARCore horizontal plane hit-testing and hardware `Anchor` locking.
- **Moulded Brick Flight Controller HUD**: Multi-touch virtual joystick, vertical altitude/throttle lever, spring-loaded horizontal rotation slider, Take Off / Land / Engine Toggle / Home action bricks, rapid-fire red laser cannon (`SHOOT`), and offscreen directional arrow indicator.
