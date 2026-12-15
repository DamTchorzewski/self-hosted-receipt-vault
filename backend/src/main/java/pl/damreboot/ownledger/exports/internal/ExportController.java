package pl.damreboot.ownledger.exports.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.spaces.api.Role;
import pl.damreboot.ownledger.spaces.api.SpaceContext;
import pl.damreboot.ownledger.spaces.api.SpaceRole;

/** Claim and sale exports of a space's items; any member may make one. */
@RestController
@RequestMapping("/api/spaces/{spaceId}/exports")
@Tag(name = "Exports", description = "A PDF summary and a ZIP with the receipts of one or more items")
class ExportController {

    private final ExportService exports;

    ExportController(ExportService exports) {
        this.exports = exports;
    }

    @GetMapping("/items.zip")
    @SpaceRole(Role.VIEWER)
    @Operation(
            operationId = "exportItemsZip",
            summary = "A ZIP with the summary PDF and every document of the items, for a claim or a sale")
    @ApiResponse(
            responseCode = "200",
            content = @Content(mediaType = "application/zip", schema = @Schema(type = "string", format = "binary")))
    void zip(
            SpaceContext space,
            @RequestParam("item") List<UUID> items,
            @RequestParam(defaultValue = "CLAIM") Purpose purpose,
            HttpServletResponse response)
            throws IOException {
        var bundle = exports.bundle(space.spaceId(), items, purpose);
        start(response, ExportService.downloadName(bundle) + ".zip", "application/zip");
        exports.writeZip(space.spaceId(), bundle, response.getOutputStream());
    }

    @GetMapping("/items.pdf")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "exportItemsPdf", summary = "The summary PDF of the items alone, for a claim or a sale")
    @ApiResponse(
            responseCode = "200",
            content = @Content(mediaType = "application/pdf", schema = @Schema(type = "string", format = "binary")))
    void pdf(
            SpaceContext space,
            @RequestParam("item") List<UUID> items,
            @RequestParam(defaultValue = "CLAIM") Purpose purpose,
            HttpServletResponse response)
            throws IOException {
        var bundle = exports.bundle(space.spaceId(), items, purpose);
        start(response, ExportService.downloadName(bundle) + ".pdf", "application/pdf");
        exports.writePdf(bundle, response.getOutputStream());
    }

    /**
     * Written straight to the response on the request's own thread: an async body would be dispatched again without the
     * caller's authentication. The bundle is checked before the first byte, so a problem still has its status.
     */
    private static void start(HttpServletResponse response, String name, String type) {
        var disposition = ContentDisposition.attachment()
                .filename(name, StandardCharsets.UTF_8)
                .build();
        response.setContentType(type);
        response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, disposition.toString());
        response.setHeader("X-Content-Type-Options", "nosniff");
    }
}
