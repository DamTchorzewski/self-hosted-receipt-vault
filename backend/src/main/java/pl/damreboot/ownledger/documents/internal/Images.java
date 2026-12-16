package pl.damreboot.ownledger.documents.internal;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.MetadataException;
import com.drew.metadata.exif.ExifIFD0Directory;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;

/** Photos turned the right way up, and small JPEG previews of them and of PDF pages. */
final class Images {

    static final int THUMBNAIL_WIDTH = 640;
    static final int THUMBNAIL_HEIGHT = 960;

    private Images() {}

    static BufferedImage read(Path file) throws IOException {
        BufferedImage image;
        try {
            image = ImageIO.read(file.toFile());
        } catch (IOException | RuntimeException e) {
            throw new Unreadable("The image is damaged or in a form OwnLedger cannot read.", e);
        }
        if (image == null) {
            throw new Unreadable("The image is damaged or in a form OwnLedger cannot read.");
        }
        return image;
    }

    /** The EXIF orientation a camera wrote (1 = as stored); 1 when there is none. */
    static int orientation(Path file) {
        try {
            var exif = ImageMetadataReader.readMetadata(file.toFile()).getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (exif != null && exif.containsTag(ExifIFD0Directory.TAG_ORIENTATION)) {
                return exif.getInt(ExifIFD0Directory.TAG_ORIENTATION);
            }
        } catch (ImageProcessingException | MetadataException | IOException e) {
            // No readable EXIF: the image is taken as stored.
        }
        return 1;
    }

    /** Applies an EXIF orientation (2-8: mirrored and/or turned by 90, 180 or 270 degrees). */
    static BufferedImage upright(BufferedImage image, int orientation) {
        if (orientation < 2 || orientation > 8) {
            return image;
        }
        int w = image.getWidth();
        int h = image.getHeight();
        var swap = orientation >= 5;
        var transform = new AffineTransform();
        switch (orientation) {
            case 2 -> transform.setTransform(-1, 0, 0, 1, w, 0);
            case 3 -> transform.setTransform(-1, 0, 0, -1, w, h);
            case 4 -> transform.setTransform(1, 0, 0, -1, 0, h);
            case 5 -> transform.setTransform(0, 1, 1, 0, 0, 0);
            case 6 -> transform.setTransform(0, 1, -1, 0, h, 0);
            case 7 -> transform.setTransform(0, -1, -1, 0, h, w);
            default -> transform.setTransform(0, -1, 1, 0, 0, w);
        }
        var turned = new BufferedImage(swap ? h : w, swap ? w : h, BufferedImage.TYPE_INT_RGB);
        var g = turned.createGraphics();
        try {
            g.drawImage(image, transform, null);
        } finally {
            g.dispose();
        }
        return turned;
    }

    /** A JPEG at most {@value THUMBNAIL_WIDTH}×{@value THUMBNAIL_HEIGHT}, transparency on white. */
    static byte[] thumbnail(BufferedImage image) throws IOException {
        var scale = Math.min(
                1.0,
                Math.min((double) THUMBNAIL_WIDTH / image.getWidth(), (double) THUMBNAIL_HEIGHT / image.getHeight()));
        var source = image;
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        // Halving in steps keeps a large photo sharp with bilinear filtering.
        while (source.getWidth() / 2 >= width && source.getHeight() / 2 >= height) {
            source = scaled(source, source.getWidth() / 2, source.getHeight() / 2);
        }
        var small = scaled(source, width, height);
        var out = new ByteArrayOutputStream();
        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (var stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            var params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(0.82f);
            writer.write(null, new IIOImage(small, null, null), params);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    static void writePng(BufferedImage image, Path file) throws IOException {
        if (!ImageIO.write(image, "png", file.toFile())) {
            throw new IOException("No PNG writer");
        }
    }

    private static BufferedImage scaled(BufferedImage image, int width, int height) {
        var result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var g = result.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.drawImage(image, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return result;
    }
}
