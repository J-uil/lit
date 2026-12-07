package com.campus.order.repository;

import com.campus.order.common.TradeOrderStatus;
import com.campus.order.entity.TradeOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TradeOrderRepository extends JpaRepository<TradeOrder, Long> {

    /** 我的订单：作为买家 */
    List<TradeOrder> findByBuyer_IdOrderByCreatedAtDesc(Long buyerId);

    /** 我的订单：作为卖家 */
    List<TradeOrder> findBySeller_IdOrderByCreatedAtDesc(Long sellerId);

    /** 查重：同一买家对同一商品是否已有进行中的订单 */
    boolean existsByBuyer_IdAndProduct_IdAndStatusIn(Long buyerId, Long productId,
                                                     Collection<TradeOrderStatus> statuses);

    /** 同一商品处于某状态的订单（确认时用于自动挤掉其他意向单） */
    List<TradeOrder> findByProduct_IdAndStatus(Long productId, TradeOrderStatus status);

    /** 定时任务：意向中且超过指定时间仍未被确认的订单 */
    List<TradeOrder> findByStatusAndCreatedAtBefore(TradeOrderStatus status, LocalDateTime time);

    Optional<TradeOrder> findByOrderNo(String orderNo);
}
