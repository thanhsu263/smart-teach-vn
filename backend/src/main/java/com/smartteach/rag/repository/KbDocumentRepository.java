package com.smartteach.rag.repository;

import com.smartteach.rag.entity.KbDocument;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface KbDocumentRepository extends JpaRepository<KbDocument, Long> {

    List<KbDocument> findByOwnerIdOrderByCreatedAtDescIdDesc(Long ownerId);

    Optional<KbDocument> findByIdAndOwnerId(Long id, Long ownerId);

    long countByOwnerId(Long ownerId);

    /** The pages of the help guide. */
    List<KbDocument> findByOwnerIdIsNull();

    /** Runs at once, so the new pages can reuse the titles (unique) in the same transaction. */
    @Modifying
    @Query("delete from KbDocument d where d.ownerId is null and d.title in :titles")
    int deleteGuidePages(Collection<String> titles);
}
