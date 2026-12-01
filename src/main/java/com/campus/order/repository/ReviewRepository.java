package com.campus.order.repository;

import com.campus.order.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByToUser_IdOrderByCreatedAtDesc(Long userId);

    Optional<Review> findByOrder_IdAndFromUser_Id(Long orderId, Long fromUserId);

    /** 一个订单可能有两条互评（双方各评一次），所以用 List */
    List<Review> findByOrder_IdOrderByCreatedAtDesc(Long orderId);

    Page<Review> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /** 平均评分（无评价时返回 null） */
    @Query("select avg(r.rating) from Review r where r.toUser.id = :userId")
    Double avgRating(@Param("userId") Long userId);

    long countByToUser_Id(Long userId);
}
