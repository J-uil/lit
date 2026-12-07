package com.campus.order.repository;

import com.campus.order.entity.SupportMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportMessageRepository extends JpaRepository<SupportMessage, Long> {

    List<SupportMessage> findByConversation_IdOrderByIdAsc(Long conversationId);

    SupportMessage findFirstByConversation_IdOrderByIdDesc(Long conversationId);

    long countByConversation_Id(Long conversationId);

    long countByConversation_IdAndIdGreaterThan(Long conversationId, Long lastId);
}
