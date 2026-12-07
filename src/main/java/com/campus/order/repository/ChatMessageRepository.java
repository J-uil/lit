package com.campus.order.repository;

import com.campus.order.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long>,
        JpaSpecificationExecutor<ChatMessage> {

    /** 某个订单的全部消息，按发送顺序 */
    List<ChatMessage> findByOrder_IdOrderByIdAsc(Long orderId);

    /** 某个订单的消息条数（后台会话列表展示） */
    long countByOrder_Id(Long orderId);

    /** 每个订单只取最后一条消息，按最新消息倒序——后台会话列表用 */
    @Query("select m from ChatMessage m where m.id in "
            + "(select max(x.id) from ChatMessage x group by x.order.id) order by m.id desc")
    List<ChatMessage> findLatestPerOrder(Pageable pageable);

    /** 某个订单的最后一条消息 */
    ChatMessage findFirstByOrder_IdOrderByIdDesc(Long orderId);

    /** 导出数据用：最近 100 条消息 */
    List<ChatMessage> findTop100ByOrderByIdDesc();

    /** 未读统计：某订单中 id 大于已读位置的消息数 */
    long countByOrder_IdAndIdGreaterThan(Long orderId, Long lastReadId);

    /** 敏感词预警：未处理数量 */
    long countByRiskFlagTrueAndRiskHandledFalse();

    /** 敏感词预警列表 */
    List<ChatMessage> findByRiskFlagTrueAndRiskHandledFalseOrderByIdDesc(Pageable pageable);

    /** 所有有消息的订单 id */
    @Query("select distinct m.order.id from ChatMessage m")
    List<Long> findOrderIdsWithMessages();
}
