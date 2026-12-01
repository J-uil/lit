package com.campus.order.repository;

import com.campus.order.entity.BrowseHistory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BrowseHistoryRepository extends JpaRepository<BrowseHistory, Long> {

    Optional<BrowseHistory> findByUser_IdAndOrder_Id(Long userId, Long orderId);

    List<BrowseHistory> findByUser_IdOrderByViewedAtDesc(Long userId);

    org.springframework.data.domain.Page<BrowseHistory> findAllByOrderByViewedAtDesc(org.springframework.data.domain.Pageable pageable);

    List<BrowseHistory> findByUser_IdOrderByViewedAtDesc(Long userId, Pageable pageable);

    long countByUser_Id(Long userId);

    long countByOrder_Id(Long orderId);

    /** 全站浏览量（按浏览次数累加） */
    @Query("select coalesce(sum(b.viewTimes), 0) from BrowseHistory b")
    long sumViewTimes();

    /** 热门订单排行：返回 [订单, 浏览总次数] */
    @Query("""
            select b.order, sum(b.viewTimes) as total
            from BrowseHistory b
            group by b.order
            order by total desc
            """)
    List<Object[]> findHotOrders(Pageable pageable);
}
