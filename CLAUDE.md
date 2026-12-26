# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run

```bash
./gradlew build                          # Compile, test, build the distribution zip
./gradlew test --tests '*Vector2DTest'   # Run one test class
./gradlew run                            # Run the game (1280x900)
./gradlew run --args=1024x768            # Run with a custom resolution
```

Java 25, with all compiler warnings treated as errors. The zip in `build/distributions` contains start scripts. Tests use JUnit Jupiter and are still few.

Omnius (`omniusVersion` in `gradle.properties`) comes from GitHub Packages, which needs a token even for public packages: `packagesToken` in `~/.gradle/gradle.properties`, or the environment variable `PACKAGES_TOKEN`. To use a local checkout instead, add `-PlocalOmnius=<absolute path to omnius>`.

## Commits and releases

Commits must follow Conventional Commits; pull requests are checked. Every push to `master` runs semantic-release, which releases by itself when there is a `feat`, `fix`, `perf` or breaking commit. Never set the version by hand. Use merge commits, not squash merges. `package.json` holds only the release tooling.

## Architecture

**Entry point:** `lu.unreal.asteroids.Asteroids` — parses optional `widthxheight` arg, then creates `RenderWindow`, `GameLoop`, and input handlers.

**Game loop:** `logic.GameLoop` runs in a daemon thread capped at 60 FPS. Each tick calls `calculateTick()` which updates all entity positions (delta-time based), checks collisions, spawns pickups, and advances level when all asteroids are destroyed.

**Rendering:** `engine.RenderWindow` (JFrame) holds a list of `RenderObject` implementations sorted by z-index. Double-buffered with two `BufferedImage`s. Every frame is redrawn; the dirty flag only avoids re-sorting by z-index when no object was added.

**Physics:** `engine.data.Vector2D` handles 2D math. All game objects extend `objects.game.AbstractGameObject` which stores position/velocity as `Vector2D` and wraps entities at screen edges.

**Collision:** `engine.utils.CollisionUtils` — projectile hits use point-in-polygon; ship-asteroid tests whether the ship's centre or hull points lie inside the asteroid's polygon (crossing edges alone are missed); pickups use distance (25px radius). Shield (3s duration) blocks all asteroid collisions.

**Weapons:** `objects.interfaces.Weapon` interface with `fireWeapon()` returning projectile lists. Four implementations: `BasicBlaster` (default, unlimited), `DoubleBlaster`, `GatlingBlaster`, `SpreadBlaster`. Weapon pickups drop on asteroid destruction (10% chance).

**Asteroids** split into 2 smaller fragments on destruction across 5 size tiers: HUGE → LARGE → MEDIUM → SMALL → TINY → gone.

**Score/UI:** `objects.Score` renders lives, level, score, and current weapon at top-left (z-index 1000). `GameOverOverlay` appears when lives reach -1.

## Key Packages

| Package | Purpose |
|---|---|
| `engine/` | RenderWindow, Vector2D, CollisionUtils, RenderObject interface |
| `logic/` | GameLoop, KeyInput, WindowInput |
| `objects/game/` | AbstractGameObject, BasicShip, Asteroid, weapons/, projectiles/, pickups/ |
| `objects/` | Score, GameOverOverlay, StarBackground, entity interfaces |
