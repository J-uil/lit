package com.campus.order.service;

import com.campus.order.common.AuthStatus;
import com.campus.order.common.BizException;
import com.campus.order.common.Role;
import com.campus.order.common.UserStatus;
import com.campus.order.common.UserType;
import com.campus.order.entity.RealNameAuth;
import com.campus.order.entity.User;
import com.campus.order.entity.Violation;
import com.campus.order.repository.RealNameAuthRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.repository.ViolationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 用户与实名认证相关业务。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final RealNameAuthRepository authRepository;
    private final ViolationRepository violationRepository;
    private final PasswordEncoder passwordEncoder;

    /* ==================== 注册 / 登录 ==================== */

    /* 统一格式校验：学号 11 位、手机号 11 位、身份证 18 位 */
    public static final int STUDENT_NO_LEN = 11;
    public static final int PHONE_LEN = 11;
    public static final int ID_CARD_LEN = 18;

    private static boolean isFixedDigits(String s, int len) {
        return s != null && s.trim().matches("\\d{" + len + "}");
    }

    /** 学号必须是 11 位纯数字 */
    private static String requireStudentNo(String studentNo) {
        String v = studentNo == null ? "" : studentNo.trim();
        if (!isFixedDigits(v, STUDENT_NO_LEN)) {
            throw new BizException("学号必须是 " + STUDENT_NO_LEN + " 位数字");
        }
        return v;
    }

    /** 手机号：选填，填了就必须是 11 位纯数字 */
    private static String checkPhone(String phone) {
        String v = phone == null ? "" : phone.trim();
        if (!v.isEmpty() && !isFixedDigits(v, PHONE_LEN)) {
            throw new BizException("手机号必须是 " + PHONE_LEN + " 位数字");
        }
        return v;
    }

    @Transactional
    public User register(String username, String rawPassword, String nickname, String phone,
                         String studentNo, String college, String avatar, UserType userType,
                         com.campus.order.common.Gender gender) {
        if (username == null || username.trim().length() < 4) {
            throw new BizException("账号至少 4 个字符");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new BizException("密码至少 6 位");
        }
        String no = requireStudentNo(studentNo);
        String ph = checkPhone(phone);
        if (college == null || college.trim().isBlank()) {
            throw new BizException("请填写所在学院");
        }
        if (userType == null) {
            throw new BizException("请选择身份：接单者或发布者");
        }
        if (userRepository.existsByUsername(username.trim())) {
            throw new BizException("该账号已被注册，请换一个");
        }
        User user = new User();
        user.setUsername(username.trim());
        // 密码用 BCrypt 加密存储，数据库里看不到明文
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setNickname(nickname == null || nickname.isBlank() ? username.trim() : nickname.trim());
        user.setPhone(ph.isEmpty() ? null : ph);
        user.setStudentNo(no);
        user.setCollege(college.trim());
        // 未上传头像时，按账号哈希从 6 张默认头像里固定取一张，保证每个账号都有头像
        if (avatar == null || avatar.isBlank()) {
            int n = Math.floorMod(username.trim().hashCode(), 6) + 1;
            avatar = "/avatars/av-" + n + ".png";
        }
        user.setAvatar(avatar);
        user.setUserType(userType);
        // 性别选填：没选按“未设置”存，不影响注册
        user.setGender(gender == null ? com.campus.order.common.Gender.UNKNOWN : gender);
        user.setRole(Role.STUDENT);
        user.setVerified(false);
        user.setCreditScore(100);
        user.setStatus(UserStatus.ACTIVE);
        return userRepository.save(user);
    }

    @Transactional
    public User login(String username, String rawPassword) {
        User user = userRepository.findByUsername(username == null ? "" : username.trim())
                .orElseThrow(() -> new BizException("账号不存在"));
        if (!passwordEncoder.matches(rawPassword == null ? "" : rawPassword, user.getPassword())) {
            throw new BizException("密码错误");
        }
        if (user.getStatus() == UserStatus.BANNED) {
            throw new BizException("账号已被封禁，请联系管理员");
        }
        user.setLastLoginAt(LocalDateTime.now());
        return userRepository.save(user);
    }

    public User getById(Long id) {
        return userRepository.findById(id).orElse(null);
    }

    public User requireUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new BizException("用户不存在"));
    }

    /**
     * 保存个人资料修改（昵称 / 手机号 / 性别）。
     * 接单者与发布者都有 15 天冷静期：上次修改未满 15 天，拒绝再次修改。
     */
    @Transactional
    public void updateProfile(User user, String nickname, String phone,
                              com.campus.order.common.Gender gender) {
        if (user.isProfileLocked()) {
            throw new BizException("资料修改后需等待 15 天冷静期，你还可以在 "
                    + user.getProfileCooldownLeftDays() + " 天后再改（"
                    + user.getNextProfileUpdateText() + " 之后）");
        }
        if (nickname != null && !nickname.isBlank()) {
            user.setNickname(nickname.trim());
        }
        String ph = checkPhone(phone);
        user.setPhone(ph.isEmpty() ? null : ph);
        if (gender != null) {
            user.setGender(gender);
        }
        user.setProfileUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    /* ==================== 实名认证 ==================== */

    /**
     * 提交实名认证。重复提交会覆盖上一次未通过的记录，并重新进入待审核。
     * 人脸核验结果只作为管理员审核参考，不直接决定认证是否通过。
     */
    @Transactional
    public RealNameAuth submitAuth(User user, String realName, String idCard, String studentNo,
                                   String college, String cardImage, String faceImage,
                                   com.campus.order.dto.FaceCheckResult faceResult) {
        if (user.isVerified()) {
            throw new BizException("你已通过实名认证，无需重复提交");
        }
        if (realName == null || realName.trim().length() < 2) {
            throw new BizException("请填写真实姓名");
        }
        if (idCard == null || !idCard.trim().matches("\\d{17}[0-9Xx]")) {
            throw new BizException("身份证号必须是 " + ID_CARD_LEN + " 位（最后一位可为 X）");
        }
        String no = requireStudentNo(studentNo);
        if (cardImage == null || cardImage.isBlank()) {
            throw new BizException("请上传学生证或校园卡照片");
        }
        if (faceImage == null || faceImage.isBlank()) {
            throw new BizException("请上传本人自拍照片，用于人脸核验");
        }

        RealNameAuth auth = authRepository.findByUser_Id(user.getId()).orElseGet(RealNameAuth::new);
        auth.setUser(user);
        auth.setRealName(realName.trim());
        auth.setIdCard(idCard.trim().toUpperCase());
        auth.setStudentNo(no);
        auth.setCollege(college);
        auth.setCardImage(cardImage);
        auth.setFaceImage(faceImage);
        if (faceResult != null) {
            auth.setFaceStatus(faceResult.getStatus());
            auth.setFaceSimilarity(faceResult.getSimilarity());
            auth.setFaceGender(faceResult.getGender());
            auth.setFaceGenderScore(faceResult.getGenderScore());
            auth.setFaceProvider(faceResult.getProvider());
            auth.setFaceDetail(faceResult.getDetail());
        } else {
            auth.setFaceStatus(com.campus.order.common.FaceCheckStatus.MANUAL);
            auth.setFaceProvider("未识别");
            auth.setFaceDetail("未获取到人脸核验结果，请管理员人工比对");
        }
        auth.setConfirmedGender(null);
        auth.setStatus(AuthStatus.PENDING);
        auth.setRejectReason(null);
        auth.setSubmitTime(LocalDateTime.now());
        auth.setAuditTime(null);
        auth.setAuditor(null);
        return authRepository.save(auth);
    }

    /** 兼容旧调用：没有人脸信息时按“需人工复核”处理 */
    @Transactional
    public RealNameAuth submitAuth(User user, String realName, String idCard, String studentNo,
                                   String college, String cardImage) {
        return submitAuth(user, realName, idCard, studentNo, college, cardImage, cardImage, null);
    }

    public RealNameAuth getAuth(Long userId) {
        return authRepository.findByUser_Id(userId).orElse(null);
    }

    /**
     * 管理员审核通过：写入认证状态，同时把用户标记为已实名。
     * confirmedGender 是管理员最终确认的性别；人脸 AI 预测只作为参考。
     */
    @Transactional
    public void approveAuth(Long authId, User admin, com.campus.order.common.Gender confirmedGender) {
        RealNameAuth auth = authRepository.findById(authId)
                .orElseThrow(() -> new BizException("认证申请不存在"));
        auth.setStatus(AuthStatus.APPROVED);
        auth.setAuditTime(LocalDateTime.now());
        auth.setAuditor(admin.getUsername());
        auth.setRejectReason(null);

        User user = auth.getUser();
        com.campus.order.common.Gender gender = confirmedGender;
        if (gender == null || gender == com.campus.order.common.Gender.UNKNOWN) {
            // 管理员没选时：优先用 AI 预测，其次用用户自填，都不算“已认证性别”
            gender = auth.getFaceGender() != null && auth.getFaceGender() != com.campus.order.common.Gender.UNKNOWN
                    ? auth.getFaceGender()
                    : user.getGender();
        }
        if (gender != null && gender != com.campus.order.common.Gender.UNKNOWN) {
            user.setGender(gender);
            user.setGenderVerified(true);
            user.setGenderVerifiedAt(LocalDateTime.now());
            auth.setConfirmedGender(gender);
        }
        authRepository.save(auth);
        user.setVerified(true);
        userRepository.save(user);
    }

    /** 兼容旧调用：不指定性别时按上述兜底规则处理 */
    @Transactional
    public void approveAuth(Long authId, User admin) {
        approveAuth(authId, admin, null);
    }

    /**
     * 管理员驳回：记录驳回原因，用户可以修改后重新提交。
     */
    @Transactional
    public void rejectAuth(Long authId, User admin, String reason) {
        RealNameAuth auth = authRepository.findById(authId)
                .orElseThrow(() -> new BizException("认证申请不存在"));
        auth.setStatus(AuthStatus.REJECTED);
        auth.setAuditTime(LocalDateTime.now());
        auth.setAuditor(admin.getUsername());
        auth.setRejectReason(reason == null || reason.isBlank() ? "资料不清晰，请重新提交" : reason.trim());
        auth.setConfirmedGender(null);
        authRepository.save(auth);

        User user = auth.getUser();
        user.setVerified(false);
        user.setGenderVerified(false);
        user.setGenderVerifiedAt(null);
        userRepository.save(user);
    }

    /* ==================== 信用分与违约 ==================== */

    /**
     * 记录一次违约并扣减信用分（信用分最低为 0）。
     *
     * @param user       被记录的用户
     * @param order      关联订单，可为空
     * @param type       违约类型
     * @param reason     说明
     * @param scoreDelta 分数变化，负数表示扣分
     */
    @Transactional
    public Violation addViolation(User user, com.campus.order.entity.ServiceOrder order,
                                  com.campus.order.common.ViolationType type,
                                  String reason, int scoreDelta, String operator) {
        Violation v = new Violation();
        v.setUser(user);
        v.setOrder(order);
        v.setType(type);
        v.setReason(reason);
        v.setScoreDelta(scoreDelta);
        v.setOperator(operator);
        violationRepository.save(v);

        int newScore = Math.max(0, (user.getCreditScore() == null ? 100 : user.getCreditScore()) + scoreDelta);
        user.setCreditScore(newScore);
        userRepository.save(user);
        return v;
    }

    /** 后台封禁 / 解封 */
    @Transactional
    public void toggleBan(Long userId) {
        User user = requireUser(userId);
        user.setStatus(user.getStatus() == UserStatus.BANNED ? UserStatus.ACTIVE : UserStatus.BANNED);
        userRepository.save(user);
    }

    /** 后台手动加减信用分 */
    @Transactional
    public void adjustCredit(Long userId, int delta, String reason, User admin) {
        User user = requireUser(userId);
        user.setCreditScore(Math.max(0, Math.min(100, user.getCreditScore() + delta)));
        userRepository.save(user);
        Violation v = new Violation();
        v.setUser(user);
        v.setType(com.campus.order.common.ViolationType.FAKE_ORDER);
        v.setReason(reason);
        v.setScoreDelta(delta);
        v.setOperator(admin.getUsername());
        violationRepository.save(v);
    }

    /** 判断用户是否具备接单资格 */
    public void assertCanTakeOrder(User user) {
        if (user == null) {
            throw new BizException("请先登录");
        }
        if (!user.isVerified()) {
            throw new BizException("接单前需完成实名认证，请到「实名认证」提交资料");
        }
        if (user.getStatus() == UserStatus.BANNED) {
            throw new BizException("账号已被封禁，无法接单");
        }
        if (user.getCreditScore() != null && user.getCreditScore() < 60) {
            throw new BizException("信用分低于 60，暂时无法接单，请先处理违约记录");
        }
    }
}
