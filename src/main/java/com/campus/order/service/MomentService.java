package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.common.Role;
import com.campus.order.entity.Moment;
import com.campus.order.entity.MomentComment;
import com.campus.order.entity.MomentLike;
import com.campus.order.entity.User;
import com.campus.order.repository.MomentCommentRepository;
import com.campus.order.repository.MomentLikeRepository;
import com.campus.order.repository.MomentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/**
 * 随手拍业务：发布（多图 + 配文）、点赞 / 取消、评论、删除。
 * 图片走 UploadService 落到 uploads 目录，和实名认证照片共用一套存储。
 */
@Service
@RequiredArgsConstructor
public class MomentService {

    private static final int MAX_IMAGES = 9;

    private final MomentRepository momentRepository;
    private final MomentLikeRepository likeRepository;
    private final MomentCommentRepository commentRepository;
    private final UploadService uploadService;

    /** 信息流（时间倒序分页） */
    public Page<Moment> feed(int page, int size) {
        return momentRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), size));
    }

    public long likeCount(Long momentId) {
        return likeRepository.countByMoment_Id(momentId);
    }

    public boolean likedBy(Long momentId, Long userId) {
        return userId != null && likeRepository.findByMoment_IdAndUser_Id(momentId, userId).isPresent();
    }

    public List<MomentComment> comments(Long momentId) {
        return commentRepository.findByMoment_IdOrderByIdAsc(momentId);
    }

    public long commentCount(Long momentId) {
        return commentRepository.countByMoment_Id(momentId);
    }

    /** 发布随手拍：至少要有文字或图片 */
    @Transactional
    public Moment publish(User author, String content, List<MultipartFile> files) {
        if (author == null) {
            throw new BizException("请先登录");
        }
        String text = content == null ? "" : content.trim();
        if (text.length() > 500) {
            throw new BizException("配文最多 500 字");
        }
        List<String> urls = new ArrayList<>();
        if (files != null) {
            for (MultipartFile f : files) {
                if (f != null && !f.isEmpty()) {
                    urls.add(uploadService.save(f));
                    if (urls.size() >= MAX_IMAGES) {
                        break;
                    }
                }
            }
        }
        if (text.isEmpty() && urls.isEmpty()) {
            throw new BizException("写点什么，或者选一张照片吧");
        }
        Moment m = new Moment();
        m.setAuthor(author);
        m.setContent(text);
        m.setImageUrls(String.join(",", urls));
        return momentRepository.save(m);
    }

    /** 点赞 / 取消点赞 */
    @Transactional
    public void toggleLike(User user, Moment moment) {
        if (user == null || moment == null) {
            return;
        }
        MomentLike exist = likeRepository.findByMoment_IdAndUser_Id(moment.getId(), user.getId()).orElse(null);
        if (exist != null) {
            likeRepository.delete(exist);
            return;
        }
        MomentLike like = new MomentLike();
        like.setMoment(moment);
        like.setUser(user);
        likeRepository.save(like);
    }

    /** 评论 */
    @Transactional
    public MomentComment comment(User user, Moment moment, String content) {
        if (user == null) {
            throw new BizException("请先登录");
        }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new BizException("说点什么再评论吧");
        }
        if (text.length() > 300) {
            throw new BizException("评论最多 300 字");
        }
        MomentComment c = new MomentComment();
        c.setMoment(moment);
        c.setAuthor(user);
        c.setContent(text);
        return commentRepository.save(c);
    }

    /** 作者本人或管理员可以删除 */
    @Transactional
    public void remove(User viewer, Moment moment) {
        boolean owner = viewer != null && moment.getAuthor() != null
                && moment.getAuthor().getId().equals(viewer.getId());
        boolean admin = viewer != null && viewer.getRole() == Role.ADMIN;
        if (!owner && !admin) {
            throw new BizException("只能删除自己发的随手拍");
        }
        Long id = moment.getId();
        likeRepository.deleteByMoment_Id(id);
        commentRepository.deleteByMoment_Id(id);
        momentRepository.delete(moment);
    }
}
