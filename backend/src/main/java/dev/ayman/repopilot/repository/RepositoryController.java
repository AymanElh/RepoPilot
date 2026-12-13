package dev.ayman.repopilot.repository;

import dev.ayman.repopilot.ingestion.IndexingJobRunner;
import dev.ayman.repopilot.ingestion.RepositoryIngestionService;
import dev.ayman.repopilot.repository.dto.IndexRepositoryRequest;
import dev.ayman.repopilot.repository.dto.RepositoryResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/repositories")
@RequiredArgsConstructor
public class RepositoryController {

    private final RepositoryIngestionService ingestionService;
    private final IndexingJobRunner jobRunner;
    private final RepositoryService repositoryService;

    @PostMapping
    public ResponseEntity<RepositoryResponse> index(@Valid @RequestBody IndexRepositoryRequest request) {
        var prepared = ingestionService.prepare(request.url());

        if (!prepared.needsIndexing()) {
            return ResponseEntity.ok(RepositoryService.toResponse(prepared.repository()));
        }

        try {
            jobRunner.run(prepared.repository().getId(), prepared.info());
        } catch (TaskRejectedException e) {
            ingestionService.markFailed(prepared.repository().getId(), "Indexing queue is full");
            throw e;
        }

        return ResponseEntity.accepted().body(RepositoryService.toResponse(prepared.repository()));
    }

    @GetMapping("/{owner}/{name}")
    public RepositoryResponse get(@PathVariable String owner, @PathVariable String name) {
        return repositoryService.get(owner, name);
    }

    @GetMapping
    public List<RepositoryResponse> list() {
        return repositoryService.list();
    }
}
