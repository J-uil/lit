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

    @Transactional
    public User register(String username, String rawPassword, String nickname, String phone,
                         String studentNo, String college, String avatar, UserType userType) {
        if (username == null || username.trim().length() < 4) {
            throw new BizException("账号至少 4 个字符");
        }
        if (rawPassword == null || rawPassword.length() < 6) {
            throw new BizException("密码至少 6 位");
        }
        if (studentNo == null || studentNo.trim().length() < 4) {
            throw new BizException("请填写正确的学号");
        }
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
        user.setPhone(phone);
        user.setStudentNo(studentNo.trim());
        user.setCollege(college.trim());
        user.setAvatar(avatar);
        user.setUserType(userType);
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

    /** 保存个人资料修改（昵称 / 手机号） */
    @Transactional
    public void updateProfile(User user) {
        userRepository.save(user);
    }

    /* ==================== 实名认证 ==================== */

    /**
     * 提交实名认证。重复提交会覆盖上一次未通过的记录，并重新进入待审核。
     */
    @Transactional
    public RealNameAuth submitAuth(User user, String realName, String idCard, String studentNo,
                                   String college, String cardImage) {
        if (user.isVerified()) {
            throw new BizException("你已通过实名认证，无需重复提交");
        }
        if (realName == null || realName.trim().length() < 2) {
            throw new BizException("请填写真实姓名");
        }
        if (idCard == null || !idCard.matches("\\d{17}[0-9Xx]")) {
            throw new BizException("身份证号格式不正确");
        }
        if (studentNo == null || studentNo.trim().length() < 4) {
            throw new BizException("请填写正确的学号");
        }
        if (cardImage == null || cardImage.isBlank()) {
            throw new BizException("请上传学生证或校园卡照片");
        }

        RealNameAuth auth = authRepository.findByUser_Id(user.getId()).orElseGet(RealNameAuth::new);
        auth.setUser(user);
        auth.setRealName(realName.trim());
        auth.setIdCard(idCard.trim().toUpperCase());
        auth.setStudentNo(studentNo.trim());
        auth.setCollege(college);
        auth.setCardImage(cardImage);
        auth.setStatus(AuthStatus.PENDING);
        auth.setRejectReason(null);
        auth.setSubmitTime(LocalDateTime.now());
        auth.setAuditTime(null);
        auth.setAuditor(null);
        return authRepository.save(auth);
    }

    public RealNameAuth getAuth(Long userId) {
        return authRepository.findByUser_Id(userId).orElse(null);
    }

    /**
     * 管理员审核通过：写入认证状态，同时把用户标记为已实名。
     */
    @Transactional
    public void approveAuth(Long authId, User admin) {
        RealNameAuth auth = authRepository.findById(authId)
                .orElseThrow(() -> new BizException("认证申请不存在"));
        auth.setStatus(AuthStatus.APPROVED);
        auth.setAuditTime(LocalDateTime.now());
        auth.setAuditor(admin.getUsername());
        auth.setRejectReason(null);
        authRepository.save(auth);

        User user = auth.getUser();
        user.setVerified(true);
        userRepository.save(user);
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
        authRepository.save(auth);

        User user = auth.getUser();
        user.setVerified(false);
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
