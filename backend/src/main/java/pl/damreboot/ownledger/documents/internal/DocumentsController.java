package pl.damreboot.ownledger.documents.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.NoSuchFileException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pl.damreboot.ownledger.spaces.api.Role;
import pl.damreboot.ownledger.spaces.api.SpaceContext;
import pl.damreboot.ownledger.spaces.api.SpaceRole;

@RestController
@Validated
@RequestMapping("/api/spaces/{spaceId}")
@Tag(name = "Documents", description = "Receipts, invoices and other files of a space, their text and tags")
class DocumentsController {

    /** A document's files never change under its id; a new reading is fetched with a new {@code ?v=}. */
    private static final CacheControl FOREVER =
            CacheControl.maxAge(Duration.ofDays(365)).cachePrivate().immutable();

    private final DocumentService documents;
    private final DocumentSearch search;

    DocumentsController(DocumentService documents, DocumentSearch search) {
        this.documents = documents;
        this.search = search;
    }

    record DocumentChange(
            @Nullable @Size(min = 1, max = Titles.MAX_TITLE) String title,
            Document.@Nullable Kind kind,
            @Nullable @Size(max = Titles.MAX_TAGS) List<@Size(min = 1, max = Titles.MAX_TAG) String> tags) {}

    @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @SpaceRole(Role.EDITOR)
    @Operation(
            operationId = "uploadDocument",
            summary = "Upload a file (PDF, JPEG, PNG, TIFF, WebP); its text is read in the background",
            description = "409 `document-exists` with `documentId` when the same file is in the space already.")
    DocumentService.DocumentDetail upload(SpaceContext space, @RequestPart("file") MultipartFile file)
            throws IOException {
        return documents.upload(space, file);
    }

    @GetMapping("/documents")
    @SpaceRole(Role.VIEWER)
    @Operation(
            operationId = "listDocuments",
            summary = "Documents of the space, newest first, or the best matches of a full-text query")
    DocumentSearch.DocumentPage list(
            SpaceContext space,
            @RequestParam(required = false) @Nullable @Size(max = 200) String q,
            @RequestParam(required = false) @Nullable String tag,
            @RequestParam(required = false) Document.@Nullable Kind kind,
            @RequestParam(required = false) Document.@Nullable Status status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "24") @Min(1) @Max(100) int size) {
        return search.find(space.spaceId(), new DocumentSearch.Filter(q, tag, kind, status), page, size);
    }

    @GetMapping("/documents/tags")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "documentTags", summary = "The tags used in the space, most used first")
    List<DocumentSearch.TagCount> tags(SpaceContext space) {
        return search.tags(space.spaceId());
    }

    @GetMapping("/documents/{documentId}")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "getDocument", summary = "A document with the text read from it")
    DocumentService.DocumentDetail get(SpaceContext space, @PathVariable UUID documentId) {
        return documents.get(space.spaceId(), documentId);
    }

    @PatchMapping("/documents/{documentId}")
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "changeDocument", summary = "Change the title, kind or tags")
    DocumentService.DocumentDetail change(
            SpaceContext space, @PathVariable UUID documentId, @Valid @RequestBody DocumentChange change) {
        return documents.change(
                space.spaceId(), documentId, new DocumentService.Change(change.title(), change.kind(), change.tags()));
    }

    @DeleteMapping("/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "deleteDocument", summary = "Delete a document and its files")
    void delete(SpaceContext space, @PathVariable UUID documentId) {
        documents.delete(space.spaceId(), documentId);
    }

    @PostMapping("/documents/{documentId}/read")
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "readDocumentAgain", summary = "Read the file again (text, OCR, thumbnail)")
    DocumentService.DocumentDetail readAgain(SpaceContext space, @PathVariable UUID documentId) {
        return documents.readAgain(space.spaceId(), documentId);
    }

    @GetMapping("/documents/{documentId}/file")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "documentFile", summary = "The original file; `download=true` asks the browser to save it")
    @ApiResponse(
            responseCode = "200",
            content =
                    @Content(
                            mediaType = "application/octet-stream",
                            schema = @Schema(type = "string", format = "binary")))
    ResponseEntity<InputStreamResource> file(
            SpaceContext space, @PathVariable UUID documentId, @RequestParam(defaultValue = "false") boolean download)
            throws IOException {
        var file = documents.original(space.spaceId(), documentId);
        var disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(file.name(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.size())
                .cacheControl(FOREVER)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new InputStreamResource(file.content()));
    }

    @GetMapping("/documents/{documentId}/thumbnail")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "documentThumbnail", summary = "A JPEG preview of the first page or the photo")
    @ApiResponse(
            responseCode = "200",
            content = @Content(mediaType = "image/jpeg", schema = @Schema(type = "string", format = "binary")))
    ResponseEntity<InputStreamResource> thumbnail(SpaceContext space, @PathVariable UUID documentId)
            throws IOException {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(FOREVER)
                .header("X-Content-Type-Options", "nosniff")
                .body(new InputStreamResource(documents.thumbnail(space.spaceId(), documentId)));
    }

    /** A row whose file is gone (removed by hand from the store) answers like a missing document. */
    @ExceptionHandler(NoSuchFileException.class)
    ResponseEntity<ProblemDetail> missingFile() {
        var problem = Problems.documentNotFound();
        return ResponseEntity.status(problem.getStatusCode()).body(problem.getBody());
    }
}
