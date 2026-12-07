package com.campus.order.repository;

import com.campus.order.entity.Moment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MomentRepository extends JpaRepository<Moment, Long> {

    /** 时间倒序的信息流 */
    Page<Moment> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByAuthor_Id(Long authorId);
}
