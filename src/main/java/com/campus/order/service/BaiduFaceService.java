package com.campus.order.service;

import com.campus.order.common.FaceCheckStatus;
import com.campus.order.common.Gender;
import com.campus.order.dto.FaceCheckResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 百度智能云人脸识别：
 * 1）人脸检测 → 性别预测（仅作参考）；
 * 2）学生证照片与本人自拍做人脸比对 → 相似度；
 * 3）任何异常都降级为“需人工复核”，绝不阻断用户提交。
 *
 * 未配置密钥时走演示模式，打包后离线也能完整走通提交与审核流程。
 */
@Service
public class BaiduFaceService implements FaceRecognitionService {

    private static final Logger log = LoggerFactory.getLogger(BaiduFaceService.class);
    private static final String PROVIDER = "百度智能云人脸识别";
    private static final String TOKEN_URL = "https://aip.baidubce.com/oauth/2.0/token";
    private static final String DETECT_URL = "https://aip.baidubce.com/rest/2.0/face/v3/detect";
    private static final String MATCH_URL = "https://aip.baidubce.com/rest/2.0/face/v3/match";

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Value("${campus.face.api-key:}")
    private String apiKey;

    @Value("${campus.face.secret-key:}")
    private String secretKey;

    @Value("${campus.face.match-threshold:75}")
    private double matchThreshold;

    /** access_token 缓存，避免每次认证都重新换取 */
    private volatile String accessToken;
    private volatile long tokenExpiresAt;

    @Override
    public boolean configured() {
        return apiKey != null && !apiKey.isBlank() && secretKey != null && !secretKey.isBlank();
    }

    @Override
    public String providerName() {
        return configured() ? PROVIDER : "演示模式（未配置百度密钥）";
    }

    @Override
    public FaceCheckResult verify(byte[] cardImage, byte[] selfie, String idCard) {
        if (!configured()) {
            return demo(idCard);
        }
        try {
            String token = token();
            String selfieBase64 = Base64.getEncoder().encodeToString(selfie);
            String cardBase64 = Base64.getEncoder().encodeToString(cardImage);

            // 1. 自拍人脸检测 + 性别预测
            JsonNode detected = detect(token, selfieBase64, "gender,quality");
            JsonNode faces = detected.path("result").path("face_list");
            if (!faces.isArray() || faces.isEmpty()) {
                return FaceCheckResult.manual(PROVIDER, "自拍照片未检测到人脸，请管理员人工比对");
            }
            JsonNode face = faces.get(0);
            String rawGender = face.path("gender").path("type").asText("");
            double probability = face.path("gender").path("probability").asDouble(0);
            Gender gender = "male".equalsIgnoreCase(rawGender) ? Gender.MALE
                    : "female".equalsIgnoreCase(rawGender) ? Gender.FEMALE : Gender.UNKNOWN;

            // 2. 学生证照片人脸检测（确认证件照里确实有人脸）
            JsonNode cardDetected = detect(token, cardBase64, "quality");
            JsonNode cardFaces = cardDetected.path("result").path("face_list");
            if (!cardFaces.isArray() || cardFaces.isEmpty()) {
                FaceCheckResult result = FaceCheckResult.manual(PROVIDER,
                        "学生证照片未检测到人脸，请管理员人工比对");
                result.setGender(gender);
                result.setGenderScore(probability);
                return result;
            }

            // 3. 人脸比对
            double score = match(token, selfieBase64, cardBase64);
            FaceCheckResult result = new FaceCheckResult();
            result.setProvider(PROVIDER);
            result.setSimilarity(score);
            result.setGender(gender);
            result.setGenderScore(probability);
            if (score >= matchThreshold) {
                result.setStatus(FaceCheckStatus.PASS);
                result.setDetail("人脸比对通过；性别为 AI 预测，须管理员确认");
            } else {
                result.setStatus(FaceCheckStatus.MANUAL);
                result.setDetail("相似度低于阈值 " + matchThreshold + "，请管理员人工复核");
            }
            return result;
        } catch (Exception e) {
            log.warn("百度人脸核验失败，转人工复核：{}", e.getMessage());
            FaceCheckResult result = FaceCheckResult.manual(PROVIDER,
                    "云端核验失败（" + shortMessage(e.getMessage()) + "），请管理员人工比对");
            result.setGender(genderFromIdCard(idCard));
            result.setGenderScore(null);
            return result;
        }
    }

    /** 未配置密钥时的演示结果：性别按身份证规则推断，明确标注为演示数据 */
    private FaceCheckResult demo(String idCard) {
        return FaceCheckResult.demo(genderFromIdCard(idCard), 92.0,
                "未配置百度 API Key / Secret Key，当前为演示结果，不作为认证依据");
    }

    private String token() throws Exception {
        long now = System.currentTimeMillis();
        if (accessToken != null && tokenExpiresAt > now + 60_000L) {
            return accessToken;
        }
        String url = TOKEN_URL
                + "?grant_type=client_credentials"
                + "&client_id=" + URLEncoder.encode(apiKey, StandardCharsets.UTF_8)
                + "&client_secret=" + URLEncoder.encode(secretKey, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();
        JsonNode json = mapper.readTree(http.send(request, HttpResponse.BodyHandlers.ofString()).body());
        if (json.path("error").isInt() && json.path("error").asInt() != 0) {
            throw new IllegalStateException("换取 access_token 失败：" + json.path("error_description").asText(""));
        }
        accessToken = json.path("access_token").asText("");
        long expires = json.path("expires_in").asLong(2592000);
        tokenExpiresAt = now + expires * 1000L;
        return accessToken;
    }

    private JsonNode detect(String token, String base64, String faceField) throws Exception {
        String body = "image=" + URLEncoder.encode(base64, StandardCharsets.UTF_8)
                + "&image_type=BASE64&face_field=" + faceField + "&max_face_num=1";
        HttpRequest request = HttpRequest.newBuilder(URI.create(DETECT_URL + "?access_token=" + token))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        JsonNode json = mapper.readTree(http.send(request, HttpResponse.BodyHandlers.ofString()).body());
        if (json.path("error_code").isInt() && json.path("error_code").asInt() != 0) {
            throw new IllegalStateException(json.path("error_msg").asText("人脸检测失败"));
        }
        return json;
    }

    private double match(String token, String selfieBase64, String cardBase64) throws Exception {
        String body = mapper.writeValueAsString(List.of(
                Map.of("image", selfieBase64, "image_type", "BASE64", "face_type", "LIVE"),
                Map.of("image", cardBase64, "image_type", "BASE64", "face_type", "IDCARD")
        ));
        HttpRequest request = HttpRequest.newBuilder(URI.create(MATCH_URL + "?access_token=" + token))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        JsonNode json = mapper.readTree(http.send(request, HttpResponse.BodyHandlers.ofString()).body());
        if (json.path("error_code").isInt() && json.path("error_code").asInt() != 0) {
            throw new IllegalStateException(json.path("error_msg").asText("人脸比对失败"));
        }
        return json.path("result").path("score").asDouble(0);
    }

    /** 身份证第 17 位：奇男偶女；格式不对时返回 UNKNOWN */
    private Gender genderFromIdCard(String idCard) {
        if (idCard == null || !idCard.matches("\\d{17}[0-9Xx]")) {
            return Gender.UNKNOWN;
        }
        int digit = idCard.charAt(16) - '0';
        return digit % 2 == 1 ? Gender.MALE : Gender.FEMALE;
    }

    private String shortMessage(String message) {
        if (message == null || message.isBlank()) {
            return "未知错误";
        }
        return message.length() > 60 ? message.substring(0, 60) : message;
    }
}
