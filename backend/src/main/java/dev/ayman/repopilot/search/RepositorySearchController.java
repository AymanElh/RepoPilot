package dev.ayman.repopilot.search;

import dev.ayman.repopilot.search.dto.CodeSearchResult;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/repositories/{owner}/{name}")
@RequiredArgsConstructor
public class RepositorySearchController {

    private final RepositorySearchService searchService;

    @GetMapping("/search")
    public List<CodeSearchResult> search(
            @PathVariable String owner,
            @PathVariable String name,
            @RequestParam @NotBlank String q
    ) {
        return searchService.search(owner, name, q);
    }
}
