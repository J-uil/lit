package com.campus.order.repository;

import com.campus.order.common.SupportStatus;
import com.campus.order.entity.SupportConversation;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupportConversationRepository extends JpaRepository<SupportConversation, Long> {

    List<SupportConversation> findByStatusOrderByIdDesc(SupportStatus status, Pageable pageable);

    List<SupportConversation> findByStatusOrderByIdDesc(SupportStatus status);

    long countByStatus(SupportStatus status);
}
