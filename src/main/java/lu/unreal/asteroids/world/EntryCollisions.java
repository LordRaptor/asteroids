package lu.unreal.asteroids.world;

/**
 * Collisions with an asteroid that is still {@linkplain Asteroid#enteringX() entering}. They count only where the
 * point of contact is inside the playfield, because nobody can see the rest of it. All places are relative to the
 * asteroid's centre.
 */
final class EntryCollisions {
    private EntryCollisions() {
    }

    /** The part of a step, from 0 to 1, in which something is inside the playfield. */
    private record Span(double from, double to) {
        private static final Span STEP = new Span(0, 1);

        /** Leaves only the time in which a place is inside. The result can be empty. */
        Span inside(double place, double way, double fieldSize) {
            if (way == 0) {
                return place >= 0 && place <= fieldSize ? this : new Span(1, 0);
            }
            double atStart = -place / way;
            double atEnd = (fieldSize - place) / way;
            return new Span(Math.max(from, Math.min(atStart, atEnd)), Math.min(to, Math.max(atStart, atEnd)));
        }

        boolean empty() {
            return !(from <= to);
        }
    }

    /**
     * Finds where a point first meets the asteroid during the last step.
     *
     * @param x where the point was before the step, as seen from where the asteroid was then
     * @param wayX the way of the point during the step
     * @return the part of the step before the hit, from 0 to 1, or NaN if it misses
     */
    static double firstHit(Asteroid asteroid, double x, double y, double wayX, double wayY) {
        double asteroidWayX = asteroid.velocityX() * World.STEP_SECONDS;
        double asteroidWayY = asteroid.velocityY() * World.STEP_SECONDS;
        Span span = inside(asteroid, asteroid.x() - asteroidWayX + x, asteroid.y() - asteroidWayY + y, wayX, wayY);
        if (span.empty()) {
            return Double.NaN;
        }
        double pathX = wayX - asteroidWayX;
        double pathY = wayY - asteroidWayY;
        double time = Polygons.firstHit(asteroid.outlineX(), asteroid.outlineY(), x + pathX * span.from,
                y + pathY * span.from, x + pathX * span.to, y + pathY * span.to);
        return span.from + time * (span.to - span.from);
    }

    /** Returns when a point of the playfield is inside, along the axes on which the asteroid is entering. */
    private static Span inside(Asteroid asteroid, double x, double y, double wayX, double wayY) {
        Span span = Span.STEP;
        if (asteroid.enteringX()) {
            span = span.inside(x, wayX, Field.WIDTH);
        }
        if (asteroid.enteringY()) {
            span = span.inside(y, wayY, Field.HEIGHT);
        }
        return span;
    }

    /**
     * Returns whether a polygon touches the asteroid where they are now. What they share reaches farthest into the
     * playfield at one of its corners, which is a corner of one of them or a place where their edges cross.
     */
    static boolean touch(Asteroid asteroid, double[] xs, double[] ys) {
        double[] outlineX = asteroid.outlineX();
        double[] outlineY = asteroid.outlineY();
        if (anyCornerInside(asteroid, xs, ys, outlineX, outlineY)
                || anyCornerInside(asteroid, outlineX, outlineY, xs, ys)) {
            return true;
        }
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
            double wayX = xs[i] - xs[j];
            double wayY = ys[i] - ys[j];
            for (int k = 0, l = outlineX.length - 1; k < outlineX.length; l = k++) {
                double crossing = Polygons.crossing(xs[j], ys[j], wayX, wayY, outlineX[l], outlineY[l],
                        outlineX[k] - outlineX[l], outlineY[k] - outlineY[l]);
                if (!Double.isNaN(crossing)
                        && inPlayfield(asteroid, xs[j] + wayX * crossing, ys[j] + wayY * crossing)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether any corner of the first polygon is in the second one and in the playfield. */
    private static boolean anyCornerInside(Asteroid asteroid, double[] xs, double[] ys, double[] otherXs,
                                           double[] otherYs) {
        for (int i = 0; i < xs.length; i++) {
            if (inPlayfield(asteroid, xs[i], ys[i]) && Polygons.contains(otherXs, otherYs, xs[i], ys[i])) {
                return true;
            }
        }
        return false;
    }

    private static boolean inPlayfield(Asteroid asteroid, double x, double y) {
        return !inside(asteroid, asteroid.x() + x, asteroid.y() + y, 0, 0).empty();
    }

    /**
     * Returns whether a polygon met the asteroid on its way to where it is now, like {@link Polygons#touchOnPath}.
     *
     * @param wayX the way of the polygon during the step, not as seen from the asteroid
     */
    static boolean touchOnPath(Asteroid asteroid, double[] xs, double[] ys, double wayX, double wayY) {
        double asteroidWayX = asteroid.velocityX() * World.STEP_SECONDS;
        double asteroidWayY = asteroid.velocityY() * World.STEP_SECONDS;
        double pathX = wayX - asteroidWayX;
        double pathY = wayY - asteroidWayY;
        for (int i = 0; i < xs.length; i++) {
            if (!Double.isNaN(firstHit(asteroid, xs[i] - pathX, ys[i] - pathY, wayX, wayY))) {
                return true;
            }
        }
        // Seen from the polygon, the corners of the asteroid move the opposite way.
        double[] outlineX = asteroid.outlineX();
        double[] outlineY = asteroid.outlineY();
        for (int i = 0; i < outlineX.length; i++) {
            Span span = inside(asteroid, asteroid.x() - asteroidWayX + outlineX[i],
                    asteroid.y() - asteroidWayY + outlineY[i], asteroidWayX, asteroidWayY);
            if (!span.empty() && !Double.isNaN(Polygons.firstHit(xs, ys,
                    outlineX[i] + pathX * (1 - span.from), outlineY[i] + pathY * (1 - span.from),
                    outlineX[i] + pathX * (1 - span.to), outlineY[i] + pathY * (1 - span.to)))) {
                return true;
            }
        }
        return false;
    }
}
