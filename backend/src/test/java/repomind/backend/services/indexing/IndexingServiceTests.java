package repomind.backend.services.indexing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.test.util.ReflectionTestUtils;

import repomind.backend.entity.IndexStatus;
import repomind.backend.entity.Repository;
import repomind.backend.entity.User;
import repomind.backend.exceptions.BadRequestException;
import repomind.backend.exceptions.NotFoundException;
import repomind.backend.repository.RepositoryRepository;
import repomind.backend.services.UserService;
import repomind.backend.services.github.GitHubRateLimiter;
import repomind.backend.services.github.GithubApiClient;

class IndexingServiceTests {
    private final UUID repoId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final Repository repo = Repository.builder().owner("owner").name("repo")
            .defaultBranch("main").indexStatus(IndexStatus.INDEXING).build();
    private final RepositoryRepository repositories = mock(RepositoryRepository.class);
    private final UserService users = mock(UserService.class);
    private final GithubApiClient github = mock(GithubApiClient.class);
    private final CodeChunker chunker = mock(CodeChunker.class);
    private final VectorStore vectors = mock(VectorStore.class);
    private final IndexingService service = new IndexingService(repositories, users, github,
            new CodeFileFilter(), chunker, mock(GitHubRateLimiter.class), vectors);

    @BeforeEach
    void configureIndexing() {
        ReflectionTestUtils.setField(service, "maxFileBytes", 1024L);
        User user = mock(User.class);
        when(repositories.findById(repoId)).thenReturn(Optional.of(repo));
        when(users.requiredById(userId)).thenReturn(user);
        when(users.decryptAccessToken(user)).thenReturn("token");
        when(github.getRepoTree("token", "owner", "repo", "main")).thenReturn(Map.of("tree", List.of(
                Map.of("type", "blob", "path", "nested/Main.java", "size", 50, "sha", "blob-sha"))));
        when(github.getBlobContent("token", "owner", "repo", "blob-sha")).thenReturn("class Main {}");
        when(chunker.chunkFile(anyString(), anyString(), anyString())).thenReturn(List.of(new Document("code")));
    }

    @Test
    void returnsTheOwnedRepositoryAfterClaimingItsIndex() {
        when(repositories.claimIndexing(eq(repoId), eq(userId), eq(IndexStatus.INDEXING), any()))
                .thenReturn(1);
        when(repositories.findByIdAndUserId(repoId, userId)).thenReturn(Optional.of(repo));

        assertSame(repo, service.startIndexing(repoId, userId));
    }

    @Test
    void rejectsASecondClaimForAnOwnedRepository() {
        when(repositories.findByIdAndUserId(repoId, userId)).thenReturn(Optional.of(repo));

        assertThrows(BadRequestException.class, () -> service.startIndexing(repoId, userId));
    }

    @Test
    void returnsNotFoundWhenTheRepositoryIsUnavailableToTheUser() {
        assertThrows(NotFoundException.class, () -> service.startIndexing(repoId, userId));
    }

    @Test
    void makesARejectedSubmissionRetryable() {
        service.markSubmissionRejected(repoId);

        assertEquals(IndexStatus.FAILED, repo.getIndexStatus());
        assertEquals("Indexing workers are busy. Please try again.", repo.getErrorMessage());
        verify(repositories).save(repo);
    }

    @Test
    void indexesTheBlobFromTheTreeAndCountsStoredChunks() {
        service.indexAsync(repoId, userId);

        verify(github).getBlobContent("token", "owner", "repo", "blob-sha");
        verify(chunker).chunkFile(repoId.toString(), "nested/Main.java", "class Main {}");
        assertEquals(IndexStatus.READY, repo.getIndexStatus());
        assertEquals(1, repo.getChunkCount());
    }

    @Test
    void rejectsTruncatedTreesBeforeDeletingExistingVectors() {
        when(github.getRepoTree("token", "owner", "repo", "main"))
                .thenReturn(Map.of("truncated", true, "tree", List.of()));

        service.indexAsync(repoId, userId);

        assertEquals(IndexStatus.FAILED, repo.getIndexStatus());
        verifyNoInteractions(vectors);
    }

    @Test
    void marksIndexFailedWhenBlobDownloadFails() {
        when(github.getBlobContent("token", "owner", "repo", "blob-sha"))
                .thenThrow(new IllegalStateException("download failed"));

        service.indexAsync(repoId, userId);

        assertEquals(IndexStatus.FAILED, repo.getIndexStatus());
        verifyNoInteractions(chunker);
    }

    @Test
    void marksIndexFailedWhenAFullBatchCannotBeStored() {
        when(chunker.chunkFile(anyString(), anyString(), anyString()))
                .thenReturn(java.util.Collections.nCopies(32, new Document("code")));
        doThrow(new IllegalStateException("write failed")).when(vectors).add(anyList());

        service.indexAsync(repoId, userId);

        assertEquals(IndexStatus.FAILED, repo.getIndexStatus());
        assertEquals(0, repo.getChunkCount());
    }

    @Test
    void marksIndexFailedWhenOldVectorsCannotBeDeleted() {
        doThrow(new IllegalStateException("delete failed")).when(vectors)
                .delete(any(org.springframework.ai.vectorstore.filter.Filter.Expression.class));

        service.indexAsync(repoId, userId);

        assertEquals(IndexStatus.FAILED, repo.getIndexStatus());
        verifyNoInteractions(chunker);
    }
}
