package com.campus.order.common;

/**
 * 业务异常：用于把“不能接单 / 未实名”等提示信息抛到页面上。
 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }
}
