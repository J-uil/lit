package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.common.Role;
import com.campus.order.common.SupportStatus;
import com.campus.order.entity.SupportConversation;
import com.campus.order.entity.SupportMessage;
import com.campus.order.entity.User;
import com.campus.order.repository.SupportConversationRepository;
import com.campus.order.repository.SupportMessageRepository;
import com.campus.order.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 独立客服工作台：会话不依赖订单，管理员可主动发起，学生也可发起咨询。
 */
@Service
@RequiredArgsConstructor
public class SupportService {

    private static final int MAX_LEN = 500;

    private final SupportConversationRepository conversationRepository;
    private final SupportMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final SensitiveWordService sensitiveWordService;

    public List<SupportConversation> conversations(String status, Pageable pageable) {
        if ("OPEN".equalsIgnoreCase(status) || "CLOSED".equalsIgnoreCase(status)) {
            return conversationRepository.findByStatusOrderByIdDesc(SupportStatus.valueOf(status.toUpperCase()), pageable);
        }
        return conversationRepository.findAll(pageable).getContent();
    }

    public List<SupportConversation> openConversations() {
        return conversationRepository.findByStatusOrderByIdDesc(SupportStatus.OPEN);
    }

    public SupportConversation get(Long id) {
        return conversationRepository.findById(id).orElse(null);
    }

    public boolean canAccess(User user, SupportConversation conversation) {
        if (user == null || conversation == null) {
            return false;
        }
        return user.getRole() == Role.ADMIN
                || (conversation.getStudent() != null && conversation.getStudent().getId().equals(user.getId()));
    }

    @Transactional
    public SupportConversation create(Long studentId, String title, User creator) {
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new BizException("学生不存在"));
        if (student.getRole() == Role.ADMIN) {
            throw new BizException("客服会话的学生账号不正确");
        }
        String t = title == null || title.isBlank() ? "平台咨询" : title.trim();
        if (t.length() > 100) {
            t = t.substring(0, 100);
        }
        SupportConversation c = new SupportConversation();
        c.setStudent(student);
        c.setTitle(t);
        c.setStatus(SupportStatus.OPEN);
        c.setCreatedBy(creator == null ? "系统" : creator.getUsername());
        return conversationRepository.save(c);
    }

    public List<SupportMessage> messages(Long conversationId) {
        return messageRepository.findByConversation_IdOrderByIdAsc(conversationId);
    }

    public long count(Long conversationId) {
        return messageRepository.countByConversation_Id(conversationId);
    }

    @Transactional
    public SupportMessage send(Long conversationId, User sender, String content) {
        SupportConversation c = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BizException("会话不存在"));
        if (!canAccess(sender, c)) {
            throw new BizException("无权参与这个会话");
        }
        if (c.getStatus() == SupportStatus.CLOSED) {
            throw new BizException("会话已结束，无法继续发言");
        }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new BizException("消息不能为空");
        }
        if (text.length() > MAX_LEN) {
            text = text.substring(0, MAX_LEN);
        }
        List<String> hits = sensitiveWordService.hits(text);
        if (!hits.isEmpty() && sensitiveWordService.isBlockMode()) {
            throw new BizException("消息包含敏感词（" + String.join("、", hits) + "），请修改后再发送");
        }
        SupportMessage m = new SupportMessage();
        m.setConversation(c);
        m.setSender(sender);
        m.setContent(text);
        m.setRiskFlag(!hits.isEmpty());
        m.setHitWords(sensitiveWordService.joinHits(hits));
        return messageRepository.save(m);
    }

    /** 管理员未读：所有进行中会话里学生发送且未被管理员读到的消息 */
    public long unreadForAdmin() {
        long total = 0;
        for (SupportConversation c : openConversations()) {
            long last = c.getAdminLastReadId() == null ? 0 : c.getAdminLastReadId();
            total += messageRepository.countByConversation_IdAndIdGreaterThan(c.getId(), last);
        }
        return total;
    }

    /** 学生未读：自己会话里管理员发送且未被学生读到的消息 */
    public long unreadForStudent(Long studentId) {
        long total = 0;
        for (SupportConversation c : openConversations()) {
            if (c.getStudent() == null || !c.getStudent().getId().equals(studentId)) {
                continue;
            }
            long last = c.getStudentLastReadId() == null ? 0 : c.getStudentLastReadId();
            total += messageRepository.countByConversation_IdAndIdGreaterThan(c.getId(), last);
        }
        return total;
    }

    @Transactional
    public void markRead(User user, Long conversationId) {
        SupportConversation c = conversationRepository.findById(conversationId).orElse(null);
        if (!canAccess(user, c)) {
            return;
        }
        SupportMessage latest = messageRepository.findFirstByConversation_IdOrderByIdDesc(conversationId);
        if (latest == null) {
            return;
        }
        if (user.getRole() == Role.ADMIN) {
            if (c.getAdminLastReadId() == null || c.getAdminLastReadId() < latest.getId()) {
                c.setAdminLastReadId(latest.getId());
            }
        } else {
            if (c.getStudentLastReadId() == null || c.getStudentLastReadId() < latest.getId()) {
                c.setStudentLastReadId(latest.getId());
            }
        }
        conversationRepository.save(c);
    }

    @Transactional
    public void close(Long conversationId) {
        SupportConversation c = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new BizException("会话不存在"));
        c.setStatus(SupportStatus.CLOSED);
        c.setClosedAt(LocalDateTime.now());
        conversationRepository.save(c);
    }
}
