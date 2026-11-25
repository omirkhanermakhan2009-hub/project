package com.ums.repository;

import com.ums.domain.CurriculumItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CurriculumItemRepository extends JpaRepository<CurriculumItem, Long> {
}
