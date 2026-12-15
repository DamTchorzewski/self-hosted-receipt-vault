package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ImagesTest {

    /** A 3×2 image, red in the top left corner: where the red pixel ends up shows the transform. */
    private static BufferedImage marked() {
        var image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 3; x++) {
            for (int y = 0; y < 2; y++) {
                image.setRGB(x, y, Color.WHITE.getRGB());
            }
        }
        image.setRGB(0, 0, Color.RED.getRGB());
        return image;
    }

    @ParameterizedTest(name = "orientation {0}")
    @CsvSource({
        // orientation, width, height, x and y of the red pixel after the turn
        "1, 3, 2, 0, 0",
        "2, 3, 2, 2, 0",
        "3, 3, 2, 2, 1",
        "4, 3, 2, 0, 1",
        "5, 2, 3, 0, 0",
        "6, 2, 3, 1, 0",
        "7, 2, 3, 1, 2",
        "8, 2, 3, 0, 2"
    })
    void turnsAPhotoTheRightWayUp(int orientation, int width, int height, int x, int y) {
        var upright = Images.upright(marked(), orientation);
        assertThat(upright.getWidth()).isEqualTo(width);
        assertThat(upright.getHeight()).isEqualTo(height);
        assertThat(upright.getRGB(x, y)).isEqualTo(Color.RED.getRGB());
    }

    @Test
    void makesASmallJpeg() throws Exception {
        var photo = new BufferedImage(4000, 3000, BufferedImage.TYPE_INT_RGB);
        var jpeg = Images.thumbnail(photo);
        var thumbnail = ImageIO.read(new ByteArrayInputStream(jpeg));
        assertThat(thumbnail.getWidth()).isEqualTo(Images.THUMBNAIL_WIDTH);
        assertThat(thumbnail.getHeight()).isEqualTo(480);
    }

    @Test
    void neverEnlargesASmallImage() throws Exception {
        var thumbnail = ImageIO.read(new ByteArrayInputStream(Images.thumbnail(marked())));
        assertThat(thumbnail.getWidth()).isEqualTo(3);
    }
}
