package fr.epita.gitpushforce.itadaki.component;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

import javax.imageio.ImageIO;

import org.springframework.stereotype.Component;

/**
 * Normalise les photos : JPEG, 1024 px maximum sur le plus grand côté.
 * Une image plus petite accélère nettement l'analyse par Ollama, sans perte utile pour reconnaître un plat.
 */
@Component
public class ImageProcessor {

    private static final int MAX_SIDE = 1024;

    public byte[] normalize(byte[] input) {
        BufferedImage source;
        try {
            source = ImageIO.read(new ByteArrayInputStream(input));
        } catch (IOException e) {
            throw new IllegalArgumentException("Image illisible", e);
        }
        if (source == null) {
            throw new IllegalArgumentException("Format d'image non supporté (JPEG ou PNG attendu)");
        }
        double ratio = Math.min(1.0, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int w = Math.max(1, (int) Math.round(source.getWidth() * ratio));
        int h = Math.max(1, (int) Math.round(source.getHeight() * ratio));

        BufferedImage target = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source, 0, 0, w, h, Color.WHITE, null); // fond blanc pour les PNG transparents
        g.dispose();

        try (var out = new ByteArrayOutputStream()) {
            ImageIO.write(target, "jpeg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
