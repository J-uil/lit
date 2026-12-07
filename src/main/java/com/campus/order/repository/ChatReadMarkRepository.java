package com.campus.order.repository;

import com.campus.order.entity.ChatReadMark;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatReadMarkRepository extends JpaRepository<ChatReadMark, Long> {

    ChatReadMark findByUser_IdAndOrder_Id(Long userId, Long orderId);
}
