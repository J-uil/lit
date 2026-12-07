package com.campus.order.common;

/**
 * 商品（可售服务/物品）状态。
 *
 * ON_SALE   在售：可被买家发起意向订单
 * RESERVED  已预留：已被某笔订单卖家确认锁定，其余意向单自动失效
 * OFF_SALE  已售出/下架：成交完成或主动下架，不再可下单
 */
public enum ProductStatus {

    ON_SALE("在售", "green"),
    RESERVED("已预留", "blue"),
    OFF_SALE("已售出/下架", "gray");

    private final String label;
    private final String color;

    ProductStatus(String label, String color) {
        this.label = label;
        this.color = color;
    }

    public String getLabel() {
        return label;
    }

    public String getColor() {
        return color;
    }
}
