package com.campus.order.repository;

import com.campus.order.entity.RealNameAuth;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RealNameAuthRepository extends JpaRepository<RealNameAuth, Long> {

    Optional<RealNameAuth> findByUser_Id(Long userId);

    List<RealNameAuth> findByStatusOrderBySubmitTimeAsc(com.campus.order.common.AuthStatus status);

    List<RealNameAuth> findAllByOrderBySubmitTimeDesc();

    long countByStatus(com.campus.order.common.AuthStatus status);
}
