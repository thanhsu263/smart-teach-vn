package com.smartteach.tool.repository;

import com.smartteach.tool.entity.ToolData;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ToolDataRepository extends JpaRepository<ToolData, Long> {

    Optional<ToolData> findByUserIdAndToolSlug(Long userId, String toolSlug);
}
