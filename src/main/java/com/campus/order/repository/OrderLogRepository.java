package com.campus.order.repository;

import com.campus.order.entity.OrderLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderLogRepository extends JpaRepository<OrderLog, Long> {

    List<OrderLog> findByOrder_IdOrderByCreatedAtAscIdAsc(Long orderId);

    List<OrderLog> findTop10ByOrder_IdOrderByCreatedAtDesc(Long orderId);
}
