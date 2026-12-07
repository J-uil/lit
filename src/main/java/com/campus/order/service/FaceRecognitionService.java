package com.campus.order.service;

import com.campus.order.dto.FaceCheckResult;

/**
 * 人脸核验接口：目前实现为百度智能云，后续可替换为其他厂商而不影响业务代码。
 */
public interface FaceRecognitionService {

    /** 学生证照片与本人自拍的人脸比对 + 性别预测 */
    FaceCheckResult verify(byte[] cardImage, byte[] selfie, String idCard);

    /** 是否已配置真实云端密钥 */
    boolean configured();

    /** 识别引擎名称，用于页面提示 */
    String providerName();
}
