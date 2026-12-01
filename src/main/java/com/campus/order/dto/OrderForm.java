package com.campus.order.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 发布需求的表单对象（Controller 接收前端提交的数据）。
 */
@Data
public class OrderForm {

    @NotBlank(message = "请填写需求标题")
    @Size(max = 60, message = "标题最多 60 字")
    private String title;

    @NotBlank(message = "请填写需求详情")
    @Size(max = 2000, message = "需求详情最多 2000 字")
    private String description;

    @NotNull(message = "请选择服务类型")
    private Long categoryId;

    @Size(max = 100)
    private String pickupAddress;

    @Size(max = 100)
    private String deliveryAddress;

    @NotNull(message = "请填写报酬")
    @DecimalMin(value = "0.01", message = "报酬必须大于 0")
    private BigDecimal reward;

    /** 期望完成时间，前端 datetime-local 控件格式 2026-11-06T18:00 */
    @NotNull(message = "请选择截止时间")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime deadline;
}
