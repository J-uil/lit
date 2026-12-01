package com.campus.order.repository;

import com.campus.order.entity.Violation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ViolationRepository extends JpaRepository<Violation, Long> {

    List<Violation> findByUser_IdOrderByCreatedAtDesc(Long userId);

    long countByUser_Id(Long userId);

    Page<Violation> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
