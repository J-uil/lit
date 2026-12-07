package com.campus.order.repository;

import com.campus.order.common.OrderStatus;
import com.campus.order.entity.ServiceOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface OrderRepository extends JpaRepository<ServiceOrder, Long> {

    /**
     * 订单大厅 / 后台订单列表的统一查询：
     * 关键字（标题或描述）、分类、状态、只看未接单，全部参数都可为空。
     */
    @Query("""
            select o from ServiceOrder o
            where (:kw is null or o.title like concat('%', :kw, '%') or o.description like concat('%', :kw, '%'))
              and (:categoryId is null or o.category.id = :categoryId)
              and (:status is null or o.status = :status)
            order by o.createdAt desc
            """)
    Page<ServiceOrder> search(@Param("kw") String kw,
                              @Param("categoryId") Long categoryId,
                              @Param("status") OrderStatus status,
                              Pageable pageable);

    List<ServiceOrder> findByPublisher_IdOrderByCreatedAtDesc(Long publisherId);

    List<ServiceOrder> findByAccepter_IdOrderByCreatedAtDesc(Long accepterId);

    /** 导出用：按条件取全量列表（不分页），参数语义与 search 一致 */
    @Query("""
            select o from ServiceOrder o
            where (:kw is null or o.title like concat('%', :kw, '%') or o.description like concat('%', :kw, '%'))
              and (:categoryId is null or o.category.id = :categoryId)
              and (:status is null or o.status = :status)
            order by o.createdAt desc
            """)
    List<ServiceOrder> searchAll(@Param("kw") String kw,
                                 @Param("categoryId") Long categoryId,
                                 @Param("status") OrderStatus status);

    List<ServiceOrder> findAllByOrderByCreatedAtDesc();

    Page<ServiceOrder> findByPublisher_IdOrderByCreatedAtDesc(Long publisherId, Pageable pageable);

    Page<ServiceOrder> findByAccepter_IdOrderByCreatedAtDesc(Long accepterId, Pageable pageable);

    Page<ServiceOrder> findByAccepter_IdAndStatusOrderByCreatedAtDesc(Long accepterId, OrderStatus status, Pageable pageable);

    List<ServiceOrder> findByStatus(OrderStatus status);

    long countByStatus(OrderStatus status);

    long countByPublisher_Id(Long publisherId);

    long countByAccepter_Id(Long accepterId);

    long countByAccepter_IdAndStatus(Long accepterId, OrderStatus status);

    long countByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    long countByStatusAndCreatedAtBetween(OrderStatus status, LocalDateTime start, LocalDateTime end);

    /** 按服务分类统计订单数量 */
    @Query("select o.category.name, count(o) from ServiceOrder o group by o.category.name order by count(o) desc")
    List<Object[]> countGroupByCategory();

    /* ==================== 资金统计（后台饼图 / 柱形图） ==================== */

    /**
     * 按订单状态汇总“报酬金额”。
     * 返回 [OrderStatus, 金额合计]，用于计算资金流动（已结算 / 在途 / 待成交 / 流失）。
     */
    @Query("select o.status, coalesce(sum(o.reward), 0) from ServiceOrder o group by o.status")
    List<Object[]> sumRewardGroupByStatus();

    /**
     * 按服务分类汇总金额：返回 [分类名, 金额合计, 订单数]，用于“每一行资金占比”柱形图。
     */
    @Query("""
            select o.category.name, coalesce(sum(o.reward), 0), count(o)
            from ServiceOrder o
            group by o.category.name
            order by coalesce(sum(o.reward), 0) desc
            """)
    List<Object[]> sumRewardGroupByCategory();

    /** 全站订单报酬总额（GMV） */
    @Query("select coalesce(sum(o.reward), 0) from ServiceOrder o")
    java.math.BigDecimal sumReward();

    /** 首页/大厅：最新可接订单 */
    List<ServiceOrder> findTop6ByStatusOrderByCreatedAtDesc(OrderStatus status);

    /** 定时任务：超时未接单的订单 */
    List<ServiceOrder> findByStatusAndDeadlineBefore(OrderStatus status, LocalDateTime time);

    /** 定时任务：已提交超过 24 小时未确认的订单 */
    List<ServiceOrder> findByStatusAndSubmittedAtBefore(OrderStatus status, LocalDateTime time);
}
