package lu.unreal.asteroids.world;

import java.util.List;

/** Helps tests to build and compare worlds. */
final class Worlds {
    private Worlds() {
    }

    /** Everything about the asteroids that can differ, exactly. */
    static String describe(List<Asteroid> asteroids) {
        StringBuilder text = new StringBuilder();
        for (Asteroid asteroid : asteroids) {
            text.append(asteroid.size())
                    .append(' ').append(asteroid.x()).append(' ').append(asteroid.y())
                    .append(' ').append(asteroid.velocityX()).append(' ').append(asteroid.velocityY())
                    .append(' ').append(asteroid.angle());
            for (int i = 0; i < asteroid.corners(); i++) {
                text.append(' ').append(asteroid.cornerX(i)).append(',').append(asteroid.cornerY(i));
            }
            text.append('\n');
        }
        return text.toString();
    }
}
