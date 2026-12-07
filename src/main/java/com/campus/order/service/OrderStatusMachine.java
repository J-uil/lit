package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.common.TradeOrderStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 意向订单状态机（配置表驱动）。
 *
 * <p>所有合法的状态迁移都集中在 {@link #TRANSITIONS} 这张配置表里维护，
 * 业务代码只调用 {@link #assertCanTransition} 做校验，不在各处散落 if/else 判断，
 * 新增或调整流转规则只需改这张表。</p>
 *
 * <pre>
 * INTENT    ──▶ CONFIRMED   卖家确认
 * INTENT    ──▶ REJECTED    卖家拒绝
 * INTENT    ──▶ CANCELLED   买家/卖家取消、超时或竞态自动取消
 * CONFIRMED ──▶ COMPLETED   买家确认完成
 * CONFIRMED ──▶ CANCELLED   成交前取消
 * REJECTED / COMPLETED / CANCELLED 为终态，不可再流转
 * </pre>
 */
@Component
public class OrderStatusMachine {

    /** 状态流转配置表：源状态 -> 允许迁移到的目标状态集合 */
    private static final Map<TradeOrderStatus, Set<TradeOrderStatus>> TRANSITIONS = new EnumMap<>(TradeOrderStatus.class);

    static {
        TRANSITIONS.put(TradeOrderStatus.INTENT, Set.of(
                TradeOrderStatus.CONFIRMED,
                TradeOrderStatus.REJECTED,
                TradeOrderStatus.CANCELLED));
        TRANSITIONS.put(TradeOrderStatus.CONFIRMED, Set.of(
                TradeOrderStatus.COMPLETED,
                TradeOrderStatus.CANCELLED));
        // 终态：无出边
        TRANSITIONS.put(TradeOrderStatus.REJECTED, Set.of());
        TRANSITIONS.put(TradeOrderStatus.COMPLETED, Set.of());
        TRANSITIONS.put(TradeOrderStatus.CANCELLED, Set.of());
    }

    /** 当前状态允许迁移到的全部目标状态（只读列表，便于页面/接口展示可执行操作） */
    public List<TradeOrderStatus> allowedTargets(TradeOrderStatus from) {
        return TRANSITIONS.getOrDefault(from, Set.of()).stream().toList();
    }

    /** 判断 from -> to 是否为合法迁移 */
    public boolean canTransition(TradeOrderStatus from, TradeOrderStatus to) {
        if (from == null || to == null || from == to) {
            return false;
        }
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    /** 校验迁移合法性，非法时抛出业务异常，阻断本次状态变更 */
    public void assertCanTransition(TradeOrderStatus from, TradeOrderStatus to) {
        if (!canTransition(from, to)) {
            throw new BizException("订单状态不允许从「"
                    + (from == null ? "?" : from.getLabel()) + "」变更为「"
                    + (to == null ? "?" : to.getLabel()) + "」");
        }
    }
}
