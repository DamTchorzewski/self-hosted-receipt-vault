package pl.damreboot.ownledger.documents.internal;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.documents.api.DocumentContents;
import pl.damreboot.ownledger.shared.SpaceId;

@Component
@Transactional(readOnly = true)
class DocumentContentsAdapter implements DocumentContents {

    private static final float PAGE_DPI = 150;

    private final Documents documents;
    private final BlobStore blobs;

    DocumentContentsAdapter(Documents documents, BlobStore blobs) {
        this.documents = documents;
        this.blobs = blobs;
    }

    @Override
    public Optional<Text> text(SpaceId spaceId, UUID documentId) {
        return documents
                .findByIdAndSpaceId(documentId, spaceId)
                .map(d -> new Text(
                        d.title(),
                        d.content(),
                        d.contentType(),
                        d.textSource() == Document.TextSource.OCR,
                        d.uploadedAt()));
    }

    @Override
    public Optional<byte[]> firstPage(SpaceId spaceId, UUID documentId, int maxSide) throws IOException {
        var found = documents.findByIdAndSpaceId(documentId, spaceId);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        var document = found.get();
        var file = Files.createTempFile("ownledger-page-", ".bin");
        try {
            try (var in = blobs.open(document.originalKey())) {
                Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            }
            BufferedImage page;
            if (document.contentType().equals(FileTypes.PDF)) {
                try (var pdf = Loader.loadPDF(file.toFile())) {
                    page = new PDFRenderer(pdf).renderImageWithDPI(0, PAGE_DPI, ImageType.RGB);
                }
            } else {
                page = Images.upright(Images.read(file), Images.orientation(file));
            }
            return Optional.of(jpeg(fit(page, maxSide)));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Override
    public Optional<Original> original(SpaceId spaceId, UUID documentId) {
        return documents.findByIdAndSpaceId(documentId, spaceId).map(d -> {
            var key = d.originalKey();
            return new Original(d.title(), d.originalName(), d.contentType(), d.sizeBytes(), () -> blobs.open(key));
        });
    }

    @Override
    public Map<UUID, String> titles(SpaceId spaceId, Collection<UUID> documentIds) {
        if (documentIds.isEmpty()) {
            return Map.of();
        }
        return documents.findBySpaceIdAndIdIn(spaceId, documentIds).stream()
                .collect(Collectors.toMap(Document::id, Document::title));
    }

    private static BufferedImage fit(BufferedImage image, int maxSide) {
        double scale = Math.min(1.0, (double) maxSide / Math.max(image.getWidth(), image.getHeight()));
        if (scale >= 1.0) {
            return image;
        }
        int width = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(image.getHeight() * scale));
        var scaled = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = scaled.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(image, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return scaled;
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        var rgb = image;
        if (image.getType() != BufferedImage.TYPE_INT_RGB) {
            rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            var graphics = rgb.createGraphics();
            graphics.drawImage(image, 0, 0, null);
            graphics.dispose();
        }
        var out = new ByteArrayOutputStream();
        ImageIO.write(rgb, "jpg", out);
        return out.toByteArray();
    }
}
