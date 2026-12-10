package fr.epita.gitpushforce.itadaki.component;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageProcessorTest {

    private final ImageProcessor processor = new ImageProcessor();

    private static byte[] image(int w, int h, String format, int type) throws IOException {
        var img = new BufferedImage(w, h, type);
        var g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, w, h);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private static BufferedImage read(byte[] jpeg) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(jpeg));
    }

    @Test
    void bigLandscapeImageIsDownscaledToTheLongestSide() throws IOException {
        var result = read(processor.normalize(image(3000, 1500, "png", BufferedImage.TYPE_INT_RGB)));
        assertThat(result.getWidth()).isEqualTo(1024);
        assertThat(result.getHeight()).isEqualTo(512);
    }

    @Test
    void bigPortraitImageKeepsItsRatio() throws IOException {
        var result = read(processor.normalize(image(1000, 4000, "png", BufferedImage.TYPE_INT_RGB)));
        assertThat(result.getHeight()).isEqualTo(1024);
        assertThat(result.getWidth()).isEqualTo(256);
    }

    @Test
    void smallImageIsNeverUpscaled() throws IOException {
        var result = read(processor.normalize(image(400, 300, "png", BufferedImage.TYPE_INT_RGB)));
        assertThat(result.getWidth()).isEqualTo(400);
        assertThat(result.getHeight()).isEqualTo(300);
    }

    @Test
    void outputIsAJpeg() throws IOException {
        byte[] out = processor.normalize(image(100, 100, "png", BufferedImage.TYPE_INT_RGB));
        assertThat(out[0]).isEqualTo((byte) 0xFF);
        assertThat(out[1]).isEqualTo((byte) 0xD8); // marqueur SOI d'un JPEG
    }

    @Test
    void transparentPngGetsAWhiteBackground() throws IOException {
        var img = new BufferedImage(50, 50, BufferedImage.TYPE_INT_ARGB); // entièrement transparent
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);

        var result = read(processor.normalize(out.toByteArray()));

        int rgb = result.getRGB(25, 25);
        assertThat((rgb >> 16) & 0xFF).isGreaterThan(240);
        assertThat((rgb >> 8) & 0xFF).isGreaterThan(240);
        assertThat(rgb & 0xFF).isGreaterThan(240);
    }

    @Test
    void notAnImageIsRejected() {
        assertThatThrownBy(() -> processor.normalize("pas une image".getBytes()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Format d'image non supporté");
    }

    @Test
    void emptyInputIsRejected() {
        assertThatThrownBy(() -> processor.normalize(new byte[0])).isInstanceOf(IllegalArgumentException.class);
    }
}
