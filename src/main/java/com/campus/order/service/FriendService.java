package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.common.FriendStatus;
import com.campus.order.common.Role;
import com.campus.order.common.UserStatus;
import com.campus.order.entity.Friendship;
import com.campus.order.entity.PrivateMessage;
import com.campus.order.entity.User;
import com.campus.order.repository.FriendshipRepository;
import com.campus.order.repository.PrivateMessageRepository;
import com.campus.order.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 好友 + 私聊业务（微信式：先加好友，再一对一聊天）。
 * 规则：
 *  - 不能加自己；被封禁账号不能发起申请；
 *  - 一对用户只保留一条关系记录，反向申请自动通过；
 *  - 私聊只对好友开放；管理员账号例外，方便答疑（学生可以直接私聊管理员）。
 */
@Service
@RequiredArgsConstructor
public class FriendService {

    private final FriendshipRepository friendshipRepository;
    private final PrivateMessageRepository privateMessageRepository;
    private final UserRepository userRepository;

    /** 会话列表里的一行 */
    public record Conversation(User peer, String preview, String timeText, long unread, Long lastId) {
    }

    /* ==================== 关系判断 ==================== */

    /** NONE / PENDING_OUT（等对方同意）/ PENDING_IN（等我同意）/ FRIEND */
    public String relation(Long meId, Long otherId) {
        if (meId == null || otherId == null) {
            return "NONE";
        }
        if (meId.equals(otherId)) {
            return "SELF";
        }
        Friendship f = friendshipRepository.findBetween(meId, otherId).orElse(null);
        if (f == null) {
            return "NONE";
        }
        if (f.isAccepted()) {
            return "FRIEND";
        }
        if (f.getStatus() == FriendStatus.REJECTED) {
            return "NONE";
        }
        return f.getRequester().getId().equals(meId) ? "PENDING_OUT" : "PENDING_IN";
    }

    public String relationLabel(Long meId, Long otherId) {
        return switch (relation(meId, otherId)) {
            case "FRIEND" -> "已是好友";
            case "PENDING_OUT" -> "已发送申请";
            case "PENDING_IN" -> "同意好友申请";
            case "SELF" -> "这是你自己";
            default -> "加为好友";
        };
    }

    public boolean areFriends(Long a, Long b) {
        return a != null && b != null && !a.equals(b) && friendshipRepository.countAcceptedBetween(a, b) > 0;
    }

    /** 能不能私聊：好友可以；管理员与任何普通用户之间也可以（答疑用） */
    public boolean canChat(Long a, Long b) {
        if (a == null || b == null || a.equals(b)) {
            return false;
        }
        if (areFriends(a, b)) {
            return true;
        }
        User ua = userRepository.findById(a).orElse(null);
        User ub = userRepository.findById(b).orElse(null);
        return (ua != null && ua.getRole() == Role.ADMIN) || (ub != null && ub.getRole() == Role.ADMIN);
    }

    /* ==================== 好友 ==================== */

    public List<User> friendsOf(Long meId) {
        List<User> list = new ArrayList<>();
        for (Friendship f : friendshipRepository.findAccepted(meId)) {
            User other = f.other(meId);
            if (other != null) {
                list.add(other);
            }
        }
        list.sort(Comparator.comparing(User::getDisplayName));
        return list;
    }

    /** 别人发给我、还没处理的申请 */
    public List<Friendship> pendingFor(Long meId) {
        return friendshipRepository.findByAddressee_IdAndStatusOrderByCreatedAtDesc(meId, FriendStatus.PENDING);
    }

    @Transactional
    public void request(User me, Long targetId) {
        if (targetId == null) {
            throw new BizException("找不到这位同学");
        }
        if (me.getId().equals(targetId)) {
            throw new BizException("不能加自己为好友");
        }
        User target = userRepository.findById(targetId).orElseThrow(() -> new BizException("找不到这位同学"));
        if (target.getStatus() == UserStatus.BANNED) {
            throw new BizException("该账号已被封禁");
        }
        if (me.getStatus() == UserStatus.BANNED) {
            throw new BizException("账号已被封禁，不能加好友");
        }
        Friendship exist = friendshipRepository.findBetween(me.getId(), targetId).orElse(null);
        if (exist != null && exist.isAccepted()) {
            throw new BizException("你们已经是好友了");
        }
        if (exist != null && exist.getStatus() == FriendStatus.PENDING) {
            if (exist.getRequester().getId().equals(me.getId())) {
                throw new BizException("申请已经发出去了，等对方同意");
            }
            // 对方也在等我同意，直接互相通过
            exist.setStatus(FriendStatus.ACCEPTED);
            exist.setHandledAt(LocalDateTime.now());
            friendshipRepository.save(exist);
            return;
        }
        if (exist != null) {
            // 被拒绝过，允许重新申请
            exist.setRequester(me);
            exist.setAddressee(target);
            exist.setStatus(FriendStatus.PENDING);
            exist.setCreatedAt(LocalDateTime.now());
            exist.setHandledAt(null);
            friendshipRepository.save(exist);
            return;
        }
        Friendship f = new Friendship();
        f.setRequester(me);
        f.setAddressee(target);
        f.setStatus(FriendStatus.PENDING);
        friendshipRepository.save(f);
    }

    @Transactional
    public void accept(User me, Long requesterId) {
        Friendship f = friendshipRepository.findByRequester_IdAndAddressee_Id(requesterId, me.getId())
                .orElseThrow(() -> new BizException("没有找到这条好友申请"));
        if (f.getStatus() != FriendStatus.PENDING) {
            return;
        }
        f.setStatus(FriendStatus.ACCEPTED);
        f.setHandledAt(LocalDateTime.now());
        friendshipRepository.save(f);
    }

    @Transactional
    public void reject(User me, Long requesterId) {
        Friendship f = friendshipRepository.findByRequester_IdAndAddressee_Id(requesterId, me.getId())
                .orElseThrow(() -> new BizException("没有找到这条好友申请"));
        f.setStatus(FriendStatus.REJECTED);
        f.setHandledAt(LocalDateTime.now());
        friendshipRepository.save(f);
    }

    /** 删除好友：直接把关系记录删掉，历史私聊保留 */
    @Transactional
    public void removeFriend(User me, Long friendId) {
        friendshipRepository.findBetween(me.getId(), friendId).ifPresent(friendshipRepository::delete);
    }

    /* ==================== 私聊 ==================== */

    @Transactional
    public PrivateMessage send(User me, Long peerId, String rawContent) {
        if (peerId == null) {
            throw new BizException("找不到聊天对象");
        }
        User peer = userRepository.findById(peerId).orElseThrow(() -> new BizException("找不到聊天对象"));
        if (peer.getId().equals(me.getId())) {
            throw new BizException("不能给自己发消息");
        }
        if (me.getStatus() == UserStatus.BANNED) {
            throw new BizException("账号已被封禁，不能发私聊");
        }
        if (!canChat(me.getId(), peerId)) {
            throw new BizException("先加为好友才能私聊");
        }
        String text = rawContent == null ? "" : rawContent.trim();
        if (text.isEmpty()) {
            throw new BizException("说点什么再发送吧");
        }
        if (text.length() > 300) {
            throw new BizException("单条消息最多 300 字");
        }
        PrivateMessage m = new PrivateMessage();
        m.setSender(me);
        m.setReceiver(peer);
        m.setContent(text);
        return privateMessageRepository.save(m);
    }

    @Transactional
    public List<PrivateMessage> conversation(Long meId, Long peerId) {
        privateMessageRepository.markRead(meId, peerId);
        return privateMessageRepository.conversation(meId, peerId);
    }

    public List<PrivateMessage> peekConversation(Long meId, Long peerId) {
        return privateMessageRepository.conversation(meId, peerId);
    }

    @Transactional
    public void markRead(Long meId, Long peerId) {
        privateMessageRepository.markRead(meId, peerId);
    }

    public long unreadTotal(Long meId) {
        return meId == null ? 0 : privateMessageRepository.countByReceiver_IdAndReadFlagFalse(meId);
    }

    public long unreadFrom(Long meId, Long peerId) {
        return privateMessageRepository.countByReceiver_IdAndSender_IdAndReadFlagFalse(meId, peerId);
    }

    /**
     * 会话列表：好友在前（没有聊过天也列出来，方便直接开口），
     * 非好友但聊过的（比如管理员答疑）排在后面，整体按最后一条消息时间倒序。
     */
    public List<Conversation> conversations(User me) {
        Map<Long, PrivateMessage> lastByPeer = new LinkedHashMap<>();
        for (PrivateMessage m : privateMessageRepository.findAllForUser(me.getId())) {
            Long peerId = m.getSender().getId().equals(me.getId()) ? m.getReceiver().getId() : m.getSender().getId();
            lastByPeer.putIfAbsent(peerId, m);
        }
        List<Conversation> list = new ArrayList<>();
        List<User> friends = friendsOf(me.getId());
        for (User f : friends) {
            PrivateMessage last = lastByPeer.remove(f.getId());
            list.add(new Conversation(f,
                    last == null ? "还没有聊过，打个招呼吧" : last.getContent(),
                    last == null ? "" : last.getListTimeText(),
                    unreadFrom(me.getId(), f.getId()),
                    last == null ? null : last.getId()));
        }
        for (Map.Entry<Long, PrivateMessage> e : lastByPeer.entrySet()) {
            User peer = userRepository.findById(e.getKey()).orElse(null);
            if (peer == null) {
                continue;
            }
            PrivateMessage last = e.getValue();
            list.add(new Conversation(peer, last.getContent(), last.getListTimeText(),
                    unreadFrom(me.getId(), peer.getId()), last.getId()));
        }
        list.sort((a, b) -> {
            long ida = a.lastId() == null ? 0 : a.lastId();
            long idb = b.lastId() == null ? 0 : b.lastId();
            return Long.compare(idb, ida);
        });
        return list;
    }

    /** 搜索可添加的同学：按昵称 / 账号 / 学号模糊查，排除自己 */
    public List<User> searchUsers(Long meId, String keyword) {
        String kw = keyword == null ? "" : keyword.trim();
        List<User> result = new ArrayList<>();
        for (User u : userRepository.findAllByOrderByIdAsc()) {
            if (u.getId().equals(meId)) {
                continue;
            }
            if (u.getStatus() == UserStatus.BANNED) {
                continue;
            }
            // 管理员不参与「找人」：学生找客服走「在线客服」，避免把后台账号列成好友候选
            if (u.getRole() == Role.ADMIN) {
                continue;
            }
            boolean hit = kw.isEmpty()
                    || (u.getDisplayName() != null && u.getDisplayName().contains(kw))
                    || (u.getUsername() != null && u.getUsername().toLowerCase().contains(kw.toLowerCase()))
                    || (u.getStudentNo() != null && u.getStudentNo().contains(kw))
                    || (u.getCollege() != null && u.getCollege().contains(kw));
            if (hit) {
                result.add(u);
            }
        }
        return result;
    }
}
