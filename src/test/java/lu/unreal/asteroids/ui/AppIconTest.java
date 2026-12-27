package lu.unreal.asteroids.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class AppIconTest {
    @Test
    void hasTheUsualSizes() {
        List<Image> images = AppIcon.images();

        assertEquals(List.of(16, 20, 24, 32, 40, 48, 64, 128, 256),
                images.stream().map(image -> image.getWidth(null)).toList());
        assertTrue(images.stream().allMatch(image -> image.getWidth(null) == image.getHeight(null)));
    }

    @Test
    void showsShipFlameAndAsteroidInEverySize() {
        for (Image image : AppIcon.images()) {
            String size = image.getWidth(null) + " pixels";
            assertVisible(image, "ship, " + size, c -> c.getRed() > 200 && c.getGreen() > 200 && c.getBlue() > 200);
            assertVisible(image, "flame, " + size, c -> c.getRed() > 200 && c.getGreen() > 200 && c.getBlue() < 60);
            assertVisible(image, "asteroid, " + size, c -> c.getRed() < 60 && c.getGreen() > 150 && c.getBlue() < 60);
        }
    }

    @Test
    void cornersAreTransparent() {
        for (Image image : AppIcon.images()) {
            int alpha = ((BufferedImage) image).getRGB(0, 0) >>> 24;
            assertTrue(alpha < 128, image.getWidth(null) + " pixels: " + alpha);
        }
    }

    /** At least one pixel in a hundred must have the colour. */
    private static void assertVisible(Image image, String what, Predicate<Color> colour) {
        BufferedImage pixels = (BufferedImage) image;
        int[] all = pixels.getRGB(0, 0, pixels.getWidth(), pixels.getHeight(), null, 0, pixels.getWidth());
        int count = 0;
        for (int pixel : all) {
            if (colour.test(new Color(pixel))) {
                count++;
            }
        }
        assertTrue(count * 100 >= all.length, what + ": only " + count);
    }
}
