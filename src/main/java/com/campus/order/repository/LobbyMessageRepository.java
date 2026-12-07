package com.campus.order.repository;

import com.campus.order.entity.LobbyMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LobbyMessageRepository extends JpaRepository<LobbyMessage, Long> {

    /** 大厅最近 60 条（倒序取，服务层反转成时间正序） */
    List<LobbyMessage> findTop60ByOrderByIdDesc();

    /** 未读角标：比已读位置更新、且不是自己发的消息条数 */
    long countByIdGreaterThanAndSender_IdNot(Long id, Long senderId);
}
