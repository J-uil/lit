package com.campus.order.repository;

import com.campus.order.entity.PrivateMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PrivateMessageRepository extends JpaRepository<PrivateMessage, Long> {

    /** 两个人的完整对话，按时间正序 */
    @Query("""
            select m from PrivateMessage m
            where (m.sender.id = :a and m.receiver.id = :b)
               or (m.sender.id = :b and m.receiver.id = :a)
            order by m.id asc
            """)
    List<PrivateMessage> conversation(@Param("a") Long a, @Param("b") Long b);

    /** 我参与的全部私聊，最新在前：用于拼会话列表 */
    @Query("""
            select m from PrivateMessage m
            where m.sender.id = :uid or m.receiver.id = :uid
            order by m.id desc
            """)
    List<PrivateMessage> findAllForUser(@Param("uid") Long uid);

    /** 某个好友发给我的未读数 */
    long countByReceiver_IdAndSender_IdAndReadFlagFalse(Long receiverId, Long senderId);

    /** 全部未读私聊数（用于全站提示音，不做导航角标） */
    long countByReceiver_IdAndReadFlagFalse(Long receiverId);

    /** 进入会话即已读 */
    @Modifying
    @Query("""
            update PrivateMessage m set m.readFlag = true
            where m.receiver.id = :me and m.sender.id = :peer and m.readFlag = false
            """)
    int markRead(@Param("me") Long me, @Param("peer") Long peer);
}
