package pl.damreboot.ownledger.search.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.spaces.api.Role;
import pl.damreboot.ownledger.spaces.api.SpaceContext;
import pl.damreboot.ownledger.spaces.api.SpaceRole;

@RestController
@Validated
@RequestMapping("/api/spaces/{spaceId}/search")
@Tag(name = "Search", description = "Documents found by what they are about, with time words understood")
class SearchController {

    private final SemanticSearch search;

    SearchController(SemanticSearch search) {
        this.search = search;
    }

    @GetMapping("/semantic")
    @SpaceRole(Role.VIEWER)
    @Operation(
            operationId = "searchByMeaning",
            summary = "Documents by meaning, e.g. \"the drill I bought last spring\" (needs the local model)")
    SemanticSearch.Results semantic(SpaceContext space, @RequestParam @NotBlank @Size(max = 300) String q) {
        return search.search(space.spaceId(), q);
    }
}
