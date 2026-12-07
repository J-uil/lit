package com.campus.order.repository;

import com.campus.order.entity.MomentComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MomentCommentRepository extends JpaRepository<MomentComment, Long> {

    List<MomentComment> findByMoment_IdOrderByIdAsc(Long momentId);

    long countByMoment_Id(Long momentId);

    void deleteByMoment_Id(Long momentId);
}
