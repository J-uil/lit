package com.campus.order.repository;

import com.campus.order.common.FriendStatus;
import com.campus.order.entity.Friendship;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    Optional<Friendship> findByRequester_IdAndAddressee_Id(Long requesterId, Long addresseeId);

    /** 两个方向都查一次，用于判断“我们俩现在是什么关系” */
    @Query("""
            select f from Friendship f
            where (f.requester.id = :a and f.addressee.id = :b)
               or (f.requester.id = :b and f.addressee.id = :a)
            """)
    Optional<Friendship> findBetween(@Param("a") Long a, @Param("b") Long b);

    /** 我的好友（不分谁是发起方） */
    @Query("""
            select f from Friendship f
            where f.status = com.campus.order.common.FriendStatus.ACCEPTED
              and (f.requester.id = :uid or f.addressee.id = :uid)
            """)
    List<Friendship> findAccepted(@Param("uid") Long uid);

    /** 别人发给我、还没处理的申请 */
    List<Friendship> findByAddressee_IdAndStatusOrderByCreatedAtDesc(Long addresseeId, FriendStatus status);

    /** 我发出去、还没被处理的申请 */
    List<Friendship> findByRequester_IdAndStatusOrderByCreatedAtDesc(Long requesterId, FriendStatus status);

    long countByAddressee_IdAndStatus(Long addresseeId, FriendStatus status);

    /** 判断是否好友（一条 SQL 就够了，用于私聊鉴权） */
    @Query("""
            select count(f) from Friendship f
            where f.status = com.campus.order.common.FriendStatus.ACCEPTED
              and ((f.requester.id = :a and f.addressee.id = :b)
                or (f.requester.id = :b and f.addressee.id = :a))
            """)
    long countAcceptedBetween(@Param("a") Long a, @Param("b") Long b);
}
