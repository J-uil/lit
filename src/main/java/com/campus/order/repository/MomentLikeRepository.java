package com.campus.order.repository;

import com.campus.order.entity.MomentLike;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MomentLikeRepository extends JpaRepository<MomentLike, Long> {

    Optional<MomentLike> findByMoment_IdAndUser_Id(Long momentId, Long userId);

    long countByMoment_Id(Long momentId);

    void deleteByMoment_Id(Long momentId);
}
