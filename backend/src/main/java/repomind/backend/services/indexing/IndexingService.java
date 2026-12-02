package repomind.backend.services.indexing;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;

import repomind.backend.entity.IndexStatus;
import repomind.backend.entity.Repository;
import repomind.backend.exceptions.BadRequestException;
import repomind.backend.exceptions.NotFoundException;
import repomind.backend.repository.RepositoryRepository;
import repomind.backend.services.UserService;
import repomind.backend.services.ai.RagSettings;
import repomind.backend.services.github.GitHubRateLimiter;
import repomind.backend.services.github.GithubApiClient;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class IndexingService {
    private static final int VECTOR_BATCH_SIZE = 32;
    private static final int PROGRESS_EVERY_N_FILES = 5;

    private record GitBlob(String path, String sha) {}

    private final RepositoryRepository repositoryRepository;
    private final UserService userService;
    private final GithubApiClient gitHubApiClient;
    private final CodeFileFilter fileFilter;
    private final CodeChunker codeChunker;
    private final GitHubRateLimiter rateLimiter;
    private final VectorStore vectorStore;

    @Value("${app.indexing.max-file-bytes:102400}")
    private long maxFileBytes;

    public Repository startIndexing(UUID repoId, UUID userId) {
        int claimed = repositoryRepository.claimIndexing(repoId, userId, IndexStatus.INDEXING, Instant.now());
        Repository repo = repositoryRepository.findByIdAndUserId(repoId, userId)
                .orElseThrow(() -> new NotFoundException("Repository not found"));
        if (claimed == 0) {
            throw new BadRequestException("Repository is already being indexed");
        }
        return repo;
    }

    public void markSubmissionRejected(UUID repoId) {
        markFailed(repoId, "Indexing workers are busy. Please try again.");
    }

    @Async("indexingExecutor")
     public void indexAsync(UUID repoId, UUID userId) {
        try {
            doIndex(repoId, userId);
        } catch (Exception ex) {
            log.error("Indexing failed for repo {}", repoId, ex);
            markFailed(repoId, ex.getMessage());
        }
    }


      private void doIndex(UUID repoId, UUID userId) {
        Repository repo = repositoryRepository.findById(repoId)
                .orElseThrow(() -> new NotFoundException("Repository not found"));
        String token = userService.decryptAccessToken(userService.requiredById(userId));

        Map<String, Object> tree = gitHubApiClient.getRepoTree(
                token, repo.getOwner(), repo.getName(), repo.getDefaultBranch());
        List<GitBlob> files = listIndexableFiles(tree);
        deleteExistingVectors(repoId.toString());

        updateProgress(repoId, files.size(), 0, 0, IndexStatus.INDEXING, null);

        List<Document> batch = new ArrayList<>();
        int processed = 0;
        int totalChunks = 0;

        for (GitBlob file : files) {
            String content = gitHubApiClient.getBlobContent(
                    token, repo.getOwner(), repo.getName(), file.sha());
            for (Document chunk : codeChunker.chunkFile(repoId.toString(), file.path(), content)) {
                batch.add(chunk);
                if (batch.size() == VECTOR_BATCH_SIZE) {
                    vectorStore.add(batch);
                    totalChunks += batch.size();
                    batch.clear();
                }
            }

            processed++;
            if (processed % PROGRESS_EVERY_N_FILES == 0 || processed == files.size()) {
                updateProgress(repoId, files.size(), processed, totalChunks, IndexStatus.INDEXING, null);
            }
            rateLimiter.pause();
        }

        if (!batch.isEmpty()) {
            vectorStore.add(batch);
            totalChunks += batch.size();
        }

        markReady(repoId, files.size(), processed, totalChunks, repo.getFullName());
    }


    private List<GitBlob> listIndexableFiles(Map<String, Object> tree) {
        if (tree == null || !(tree.get("tree") instanceof List<?> entries)) {
            throw new IllegalStateException("GitHub returned an invalid repository tree");
        }
        if (Boolean.TRUE.equals(tree.get("truncated"))) {
            throw new IllegalStateException("GitHub returned a truncated repository tree");
        }

        List<GitBlob> files = new ArrayList<>();
        for (Object item : entries) {
            if (!(item instanceof Map<?, ?> entry)) {
                throw new IllegalStateException("GitHub returned an invalid tree entry");
            }
            if (!"blob".equals(entry.get("type")) || "120000".equals(entry.get("mode"))) {
                continue;
            }
            if (!(entry.get("path") instanceof String path) || !(entry.get("size") instanceof Number size)
                    || !(entry.get("sha") instanceof String sha) || sha.isBlank()) {
                throw new IllegalStateException("GitHub returned an invalid tree blob");
            }
            if (fileFilter.isEligible(path, size.longValue(), maxFileBytes)) {
                files.add(new GitBlob(path, sha));
            }
        }
        return files;
    }

    private void deleteExistingVectors(String repoId) {
        var filter = new FilterExpressionBuilder().eq(RagSettings.METADATA_REPO_ID, repoId).build();
        vectorStore.delete(filter);
    }

      @Transactional
    protected void updateProgress(
            UUID repoId,
            int total,
            int processed,
            int chunks,
            IndexStatus status,
            String error) {
        repositoryRepository.findById(repoId).ifPresent(repo -> {
            repo.setFilesTotal(total);
            repo.setFilesProcessed(processed);
            repo.setChunkCount(chunks);
            repo.setIndexStatus(status);
            repo.setErrorMessage(error);
            repo.setUpdatedAt(Instant.now());
            repositoryRepository.save(repo);
        });
    }

      @Transactional
    protected void markReady(UUID repoId, int totalFiles, int processedFiles, int totalChunks, String fullName) {
        repositoryRepository.findById(repoId).ifPresent(repo -> {
            repo.setIndexStatus(IndexStatus.READY);
            repo.setFilesTotal(totalFiles);
            repo.setFilesProcessed(processedFiles);
            repo.setChunkCount(totalChunks);
            repo.setIndexedAt(Instant.now());
            repo.setErrorMessage(null);
            repo.setUpdatedAt(Instant.now());
            repositoryRepository.save(repo);
        });
        log.info("Indexed {} files ({} chunks) for {}", processedFiles, totalChunks, fullName);
    }

     @Transactional
    protected void markFailed(UUID repoId, String message) {
        repositoryRepository.findById(repoId).ifPresent(repo -> {
            repo.setIndexStatus(IndexStatus.FAILED);
            repo.setErrorMessage(message != null && message.length() > 2000
                    ? message.substring(0, 2000)
                    : message);
            repo.setUpdatedAt(Instant.now());
            repositoryRepository.save(repo);
        });
    }

}
