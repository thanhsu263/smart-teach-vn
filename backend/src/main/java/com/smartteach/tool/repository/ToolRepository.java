package com.smartteach.tool.repository;

import com.smartteach.tool.entity.Tool;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ToolRepository extends JpaRepository<Tool, Long> {

    List<Tool> findAllByOrderByPositionAscIdAsc();

    List<Tool> findByEnabledTrueOrderByPositionAscIdAsc();

    boolean existsBySlug(String slug);

    @Query("select coalesce(max(t.position), 0) from Tool t")
    int maxPosition();
}
