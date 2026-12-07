package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.common.Role;
import com.campus.order.entity.ChatMessage;
import com.campus.order.entity.ChatReadMark;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.ChatMessageRepository;
import com.campus.order.repository.ChatReadMarkRepository;
import com.campus.order.repository.OrderRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 订单沟通：一个订单对应一个三人聊天室（买家 / 卖家 / 管理员）。
 * 负责权限、消息读写、敏感词预警、未读统计和后台检索。
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    /** 单条消息长度上限，和表字段保持一致 */
    private static final int MAX_LEN = 500;

    private final ChatMessageRepository chatRepository;
    private final ChatReadMarkRepository readMarkRepository;
    private final OrderRepository orderRepository;
    private final SensitiveWordService sensitiveWordService;

    /** 能否进入这笔订单的聊天：买家、卖家、管理员可以，其他同学不行 */
    public boolean canChat(User user, ServiceOrder order) {
        if (user == null || order == null) {
            return false;
        }
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        if (order.getPublisher() != null && order.getPublisher().getId().equals(user.getId())) {
            return true;
        }
        return order.getAccepter() != null && order.getAccepter().getId().equals(user.getId());
    }

    public boolean canChat(User user, Long orderId) {
        return canChat(user, orderRepository.findById(orderId).orElse(null));
    }

    /** 读某个订单的全部消息（按发送顺序） */
    public List<ChatMessage> messages(Long orderId) {
        return chatRepository.findByOrder_IdOrderByIdAsc(orderId);
    }

    public long count(Long orderId) {
        return chatRepository.countByOrder_Id(orderId);
    }

    /** 后台会话列表：每个有消息的订单只显示最后一条 */
    public List<ChatMessage> conversations(int limit) {
        return chatRepository.findLatestPerOrder(PageRequest.of(0, Math.max(limit, 1)));
    }

    /** 发消息；只有聊天室里的三方可以发。敏感词默认只标记预警 */
    @Transactional
    public ChatMessage send(Long orderId, User sender, String content) {
        ServiceOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException("订单不存在"));
        if (!canChat(sender, order)) {
            throw new BizException("只有这笔订单的买家、卖家和管理员可以发消息");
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
        ChatMessage m = new ChatMessage();
        m.setOrder(order);
        m.setSender(sender);
        m.setContent(text);
        m.setRiskFlag(!hits.isEmpty());
        m.setHitWords(sensitiveWordService.joinHits(hits));
        return chatRepository.save(m);
    }

    /* ==================== 未读统计 ==================== */

    /** 某订单当前用户的未读条数 */
    public long unread(User user, Long orderId) {
        if (user == null || orderId == null) {
            return 0;
        }
        ChatReadMark mark = readMarkRepository.findByUser_IdAndOrder_Id(user.getId(), orderId);
        Long last = mark == null ? null : mark.getLastMessageId();
        if (last == null || last <= 0) {
            return chatRepository.countByOrder_Id(orderId);
        }
        return chatRepository.countByOrder_IdAndIdGreaterThan(orderId, last);
    }

    /** 当前用户所有可见会话的未读总数 */
    public long totalUnread(User user) {
        if (user == null) {
            return 0;
        }
        long total = 0;
        for (Long orderId : chatRepository.findOrderIdsWithMessages()) {
            if (canChat(user, orderId)) {
                total += unread(user, orderId);
            }
        }
        return total;
    }

    /** 打开聊天室时把已读位置推进到最新消息 */
    @Transactional
    public void markRead(User user, Long orderId) {
        if (user == null || orderId == null) {
            return;
        }
        ChatMessage latest = chatRepository.findFirstByOrder_IdOrderByIdDesc(orderId);
        if (latest == null) {
            return;
        }
        ChatReadMark mark = readMarkRepository.findByUser_IdAndOrder_Id(user.getId(), orderId);
        if (mark == null) {
            mark = new ChatReadMark();
            mark.setUser(user);
            mark.setOrder(orderRepository.getReferenceById(orderId));
            mark.setLastMessageId(latest.getId());
            mark.setReadAt(LocalDateTime.now());
        } else if (mark.getLastMessageId() == null || mark.getLastMessageId() < latest.getId()) {
            mark.setLastMessageId(latest.getId());
            mark.setReadAt(LocalDateTime.now());
        }
        readMarkRepository.save(mark);
    }

    /* ==================== 后台检索与预警处理 ==================== */

    /** 消息检索：关键词 / 订单 / 发送人 / 时间 / 仅敏感词 */
    public Page<ChatMessage> search(String kw, Long orderId, Long senderId,
                                    LocalDateTime from, LocalDateTime to,
                                    Boolean onlyRisk, Pageable pageable) {
        Specification<ChatMessage> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (kw != null && !kw.isBlank()) {
                predicates.add(cb.like(root.get("content"), "%" + kw.trim() + "%"));
            }
            if (orderId != null) {
                predicates.add(cb.equal(root.get("order").get("id"), orderId));
            }
            if (senderId != null) {
                predicates.add(cb.equal(root.get("sender").get("id"), senderId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
            }
            if (Boolean.TRUE.equals(onlyRisk)) {
                predicates.add(cb.isTrue(root.get("riskFlag")));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return chatRepository.findAll(spec, pageable);
    }

    public long pendingRiskCount() {
        return chatRepository.countByRiskFlagTrueAndRiskHandledFalse();
    }

    public List<ChatMessage> pendingRisks(Pageable pageable) {
        return chatRepository.findByRiskFlagTrueAndRiskHandledFalseOrderByIdDesc(pageable);
    }

    @Transactional
    public void handleRisk(Long messageId, User admin, String remark) {
        ChatMessage m = chatRepository.findById(messageId)
                .orElseThrow(() -> new BizException("消息不存在"));
        m.setRiskHandled(true);
        m.setRiskHandler(admin == null ? "系统" : admin.getUsername());
        m.setRiskHandleAt(LocalDateTime.now());
        m.setRiskRemark(remark);
        chatRepository.save(m);
    }
}
