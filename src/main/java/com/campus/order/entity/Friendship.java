package com.campus.order.entity;

import com.campus.order.common.FriendStatus;
import com.campus.order.common.TimeUtil;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 好友关系：一个方向一行。
 * requester 发起申请，addressee 收到申请；status = ACCEPTED 之后双方可以私聊。
 * 同一对用户只保留一行，反向再申请时复用这一行。
 */
@Data
@Entity
@Table(name = "t_friendship", indexes = {
        @Index(name = "idx_friend_requester", columnList = "requester_id"),
        @Index(name = "idx_friend_addressee", columnList = "addressee_id")
})
public class Friendship {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 发起申请的人 */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    /** 收到申请的人 */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "addressee_id", nullable = false)
    private User addressee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private FriendStatus status = FriendStatus.PENDING;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime handledAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = FriendStatus.PENDING;
        }
    }

    /** 从 meId 的视角看，对方是谁 */
    public User other(Long meId) {
        return requester != null && requester.getId().equals(meId) ? addressee : requester;
    }

    public boolean isAccepted() {
        return status == FriendStatus.ACCEPTED;
    }

    public String getCreatedText() {
        return TimeUtil.full(createdAt);
    }
}
