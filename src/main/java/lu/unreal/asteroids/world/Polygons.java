package lu.unreal.asteroids.world;

import java.util.Arrays;

/** Geometry of closed polygons, given as the coordinates of their corners. They need not be convex. */
final class Polygons {
    private Polygons() {
    }

    static boolean contains(double[] xs, double[] ys, double x, double y) {
        boolean inside = false;
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
            if ((ys[i] > y) != (ys[j] > y) && x < (xs[j] - xs[i]) * (y - ys[i]) / (ys[j] - ys[i]) + xs[i]) {
                inside = !inside;
            }
        }
        return inside;
    }

    /**
     * Finds where a straight path first meets a polygon.
     *
     * @return the part of the path before the hit, from 0 to 1; 0 if the path starts inside, NaN if it misses
     */
    static double firstHit(double[] xs, double[] ys, double x0, double y0, double x1, double y1) {
        if (contains(xs, ys, x0, y0)) {
            return 0;
        }
        double pathX = x1 - x0;
        double pathY = y1 - y0;
        double first = Double.NaN;
        for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
            double edgeX = xs[i] - xs[j];
            double edgeY = ys[i] - ys[j];
            double cross = pathX * edgeY - pathY * edgeX;
            if (cross == 0) {
                continue; // Parallel. A path along this edge meets the neighbouring edges at their corners.
            }
            double toEdgeX = xs[j] - x0;
            double toEdgeY = ys[j] - y0;
            double alongPath = (toEdgeX * edgeY - toEdgeY * edgeX) / cross;
            double alongEdge = (toEdgeX * pathY - toEdgeY * pathX) / cross;
            if (alongPath >= 0 && alongPath <= 1 && alongEdge >= 0 && alongEdge <= 1 && !(alongPath >= first)) {
                first = alongPath;
            }
        }
        return first;
    }

    /** Returns whether two polygons share at least one point: their edges meet, or one contains the other. */
    static boolean touch(double[] axs, double[] ays, double[] bxs, double[] bys) {
        for (int i = 0, j = axs.length - 1; i < axs.length; j = i++) {
            for (int k = 0, l = bxs.length - 1; k < bxs.length; l = k++) {
                if (edgesMeet(axs[j], ays[j], axs[i], ays[i], bxs[l], bys[l], bxs[k], bys[k])) {
                    return true;
                }
            }
        }
        // Without meeting edges, either all corners of one polygon are inside the other or none.
        return contains(axs, ays, bxs[0], bys[0]) || contains(bxs, bys, axs[0], ays[0]);
    }

    /**
     * Returns whether a polygon met another one on its way to where it is now. When two polygons first meet, a corner
     * of one of them reaches an edge of the other, so it is enough to follow the corners.
     *
     * @param pathX the way that polygon a has moved, as seen from polygon b
     */
    static boolean touchOnPath(double[] axs, double[] ays, double[] bxs, double[] bys, double pathX, double pathY) {
        for (int i = 0; i < axs.length; i++) {
            if (!Double.isNaN(firstHit(bxs, bys, axs[i] - pathX, ays[i] - pathY, axs[i], ays[i]))) {
                return true;
            }
        }
        // Seen from polygon a, the corners of polygon b move the opposite way.
        for (int i = 0; i < bxs.length; i++) {
            if (!Double.isNaN(firstHit(axs, ays, bxs[i] + pathX, bys[i] + pathY, bxs[i], bys[i]))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Cuts off what is outside of two limits. If that leaves several pieces, they stay connected by lines along the
     * limit.
     *
     * @param polygon the x and the y of the corners. It is not changed.
     * @param axis 0 for limits of x, 1 for limits of y
     * @return the same for what is left, without corners if that is nothing
     */
    static double[][] between(double[][] polygon, int axis, double low, double high) {
        return cut(cut(polygon, axis, low, 1), axis, high, -1);
    }

    /** Keeps what is above the limit if the sign is 1, and what is below it if the sign is -1. */
    private static double[][] cut(double[][] polygon, int axis, double limit, int sign) {
        double[] along = polygon[axis];
        double[] across = polygon[1 - axis];
        double[][] left = new double[2][2 * along.length];
        int count = 0;
        for (int i = 0, j = along.length - 1; i < along.length; j = i++) {
            boolean keep = (along[i] - limit) * sign > 0;
            if (keep != (along[j] - limit) * sign > 0) {
                left[axis][count] = limit;
                left[1 - axis][count++] = across[j]
                        + (across[i] - across[j]) * (limit - along[j]) / (along[i] - along[j]);
            }
            if (keep) {
                left[axis][count] = along[i];
                left[1 - axis][count++] = across[i];
            }
        }
        return new double[][] {Arrays.copyOf(left[0], count), Arrays.copyOf(left[1], count)};
    }

    private static boolean edgesMeet(double ax, double ay, double bx, double by,
                                     double cx, double cy, double dx, double dy) {
        // Overlapping bounds make the test below right for edges on one line too.
        if (Math.max(ax, bx) < Math.min(cx, dx) || Math.max(cx, dx) < Math.min(ax, bx)
                || Math.max(ay, by) < Math.min(cy, dy) || Math.max(cy, dy) < Math.min(ay, by)) {
            return false;
        }
        return !sameSide(side(ax, ay, bx, by, cx, cy), side(ax, ay, bx, by, dx, dy))
                && !sameSide(side(cx, cy, dx, dy, ax, ay), side(cx, cy, dx, dy, bx, by));
    }

    private static boolean sameSide(double side1, double side2) {
        return side1 > 0 && side2 > 0 || side1 < 0 && side2 < 0;
    }

    /** Positive on one side of the line from a to b, negative on the other, 0 on the line. */
    private static double side(double ax, double ay, double bx, double by, double x, double y) {
        return (bx - ax) * (y - ay) - (by - ay) * (x - ax);
    }
}
