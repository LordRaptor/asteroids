# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run

```bash
mvn clean compile        # Compile
mvn clean package        # Build fat JAR → target/asteroids-1.1.0-jar-with-dependencies.jar
java -jar target/asteroids-1.1.0-jar-with-dependencies.jar           # Run default (1280x900)
java -jar target/asteroids-1.1.0-jar-with-dependencies.jar 1024x768  # Run custom resolution
```

No test framework is configured — there are no tests in this project.

## Architecture

**Entry point:** `lu.unreal.asteroids.Asteroids` — parses optional `widthxheight` arg, then creates `RenderWindow`, `GameLoop`, and input handlers.

**Game loop:** `logic.GameLoop` runs in a daemon thread capped at 60 FPS. Each tick calls `calculateTick()` which updates all entity positions (delta-time based), checks collisions, spawns pickups, and advances level when all asteroids are destroyed.

**Rendering:** `engine.RenderWindow` (JFrame) holds a list of `RenderObject` implementations sorted by z-index. Double-buffered with two `BufferedImage`s; dirty-flag optimization skips repaints when nothing changed.

**Physics:** `engine.data.Vector2D` handles 2D math. All game objects extend `objects.game.AbstractGameObject` which stores position/velocity as `Vector2D` and wraps entities at screen edges.

**Collision:** `engine.utils.CollisionUtils` — projectile hits use point-in-polygon; ship-asteroid uses polygon-polygon; pickups use distance (25px radius). Shield (3s duration) blocks all asteroid collisions.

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
