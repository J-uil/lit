package com.campus.order.repository;

import com.campus.order.entity.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

    List<Announcement> findAllByOrderByTopDescCreatedAtDesc();

    List<Announcement> findTop3ByOrderByTopDescCreatedAtDesc();
}
