package repomind.backend.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import repomind.backend.entity.IndexStatus;
import repomind.backend.entity.Repository;

public interface RepositoryRepository extends JpaRepository<Repository, UUID> {
    List<Repository> findByUserIdOrderByFullNameAsc(UUID userId);

    Optional<Repository> findByIdAndUserId(UUID id, UUID userId);

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Repository r
            set r.indexStatus = :status, r.filesProcessed = 0, r.filesTotal = 0,
                r.chunkCount = 0, r.errorMessage = null, r.updatedAt = :updatedAt
            where r.id = :repoId and r.userId = :userId and r.indexStatus <> :status
            """)
    int claimIndexing(UUID repoId, UUID userId, IndexStatus status, Instant updatedAt);

    Optional<Repository> findByUserIdAndGithubRepoId(UUID userId, Long githubRepoId);
}
