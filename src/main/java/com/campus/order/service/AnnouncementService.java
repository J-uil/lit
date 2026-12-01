package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.entity.Announcement;
import com.campus.order.entity.User;
import com.campus.order.repository.AnnouncementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 系统公告业务。
 */
@Service
@RequiredArgsConstructor
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;

    public List<Announcement> listAll() {
        return announcementRepository.findAllByOrderByTopDescCreatedAtDesc();
    }

    public List<Announcement> latest() {
        return announcementRepository.findTop3ByOrderByTopDescCreatedAtDesc();
    }

    public Announcement getById(Long id) {
        return announcementRepository.findById(id).orElseThrow(() -> new BizException("公告不存在"));
    }

    /** 阅读量 +1（打开详情时调用） */
    @Transactional
    public Announcement read(Long id) {
        Announcement a = getById(id);
        a.setViews(a.getViews() + 1);
        return announcementRepository.save(a);
    }

    @Transactional
    public Announcement publish(String title, String content, boolean top, User admin) {
        if (title == null || title.isBlank()) {
            throw new BizException("请填写公告标题");
        }
        if (content == null || content.isBlank()) {
            throw new BizException("请填写公告内容");
        }
        Announcement a = new Announcement();
        a.setTitle(title.trim());
        a.setContent(content.trim());
        a.setTop(top);
        a.setPublisher(admin.getDisplayName());
        return announcementRepository.save(a);
    }

    @Transactional
    public void delete(Long id) {
        announcementRepository.deleteById(id);
    }

    @Transactional
    public void toggleTop(Long id) {
        Announcement a = getById(id);
        a.setTop(!a.isTop());
        announcementRepository.save(a);
    }
}
