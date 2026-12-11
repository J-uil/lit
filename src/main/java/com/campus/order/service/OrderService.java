package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.common.OrderAction;
import com.campus.order.common.OrderStatus;
import com.campus.order.common.TimeUtil;
import com.campus.order.common.ViolationType;
import com.campus.order.dto.OrderForm;
import com.campus.order.entity.BrowseHistory;
import com.campus.order.entity.Category;
import com.campus.order.entity.OrderLog;
import com.campus.order.entity.Review;
import com.campus.order.entity.ServiceOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.BrowseHistoryRepository;
import com.campus.order.repository.CategoryRepository;
import com.campus.order.repository.OrderLogRepository;
import com.campus.order.repository.OrderRepository;
import com.campus.order.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 订单核心业务：发布 → 接单 → 执行 → 提交 → 确认，以及取消 / 违约 / 浏览记录。
 * 每个改变订单状态的动作都必须写一条 OrderLog，保证全过程可追溯。
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderLogRepository logRepository;
    private final CategoryRepository categoryRepository;
    private final BrowseHistoryRepository browseRepository;
    private final ReviewRepository reviewRepository;
    private final UserService userService;

    /* ==================== 查询 ==================== */

    public Page<ServiceOrder> search(String keyword, Long categoryId, OrderStatus status, Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return orderRepository.search(kw, categoryId, status, pageable);
    }

    public ServiceOrder getById(Long id) {
        return orderRepository.findById(id).orElseThrow(() -> new BizException("订单不存在"));
    }

    public List<OrderLog> logs(ServiceOrder order) {
        return logRepository.findByOrder_IdOrderByCreatedAtAscIdAsc(order.getId());
    }

    /* ==================== 发布 ==================== */

    @Transactional
    public ServiceOrder publish(OrderForm form, User publisher) {
        // 发布同样要求实名：避免匿名发布虚假需求、出事找不到人
        userService.assertCanTakeOrder(publisher);
        if (form.getDeadline().isBefore(LocalDateTime.now())) {
            throw new BizException("截止时间必须晚于当前时间");
        }
        Category category = categoryRepository.findById(form.getCategoryId())
                .orElseThrow(() -> new BizException("服务类型不存在"));

        ServiceOrder order = new ServiceOrder();
        order.setOrderNo(generateOrderNo());
        order.setTitle(form.getTitle().trim());
        order.setDescription(form.getDescription().trim());
        order.setCategory(category);
        order.setPublisher(publisher);
        order.setPickupAddress(form.getPickupAddress());
        order.setDeliveryAddress(form.getDeliveryAddress());
        order.setReward(form.getReward());
        order.setDeadline(form.getDeadline());
        order.setStatus(OrderStatus.PENDING);
        ServiceOrder saved = orderRepository.save(order);

        writeLog(saved, publisher, OrderAction.CREATE,
                publisher.getDisplayName() + " 发布了「" + saved.getTitle() + "」，等待接单");
        return saved;
    }

    /** 订单号：CO + 年月日时分秒 + 3 位随机数 */
    private String generateOrderNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int random = ThreadLocalRandom.current().nextInt(100, 999);
        return "CO" + time + random;
    }

    /* ==================== 接单 ==================== */

    @Transactional
    public void accept(Long orderId, User accepter) {
        ServiceOrder order = getById(orderId);
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BizException("该订单已被接单或已结束，无法再接单");
        }
        if (order.getPublisher().getId().equals(accepter.getId())) {
            throw new BizException("不能接自己发布的订单");
        }
        userService.assertCanTakeOrder(accepter);

        order.setAccepter(accepter);
        order.setStatus(OrderStatus.ACCEPTED);
        order.setAcceptedAt(LocalDateTime.now());
        orderRepository.save(order);

        writeLog(order, accepter, OrderAction.ACCEPT,
                accepter.getDisplayName() + " 接单（信用分 " + accepter.getCreditScore() + "），订单已锁定给他");
    }

    /* ==================== 执行 / 提交 / 确认 ==================== */

    @Transactional
    public void start(Long orderId, User operator) {
        ServiceOrder order = getById(orderId);
        assertIsAccepter(order, operator);
        if (order.getStatus() != OrderStatus.ACCEPTED) {
            throw new BizException("只有「已接单」状态才能开始执行");
        }
        order.setStatus(OrderStatus.IN_PROGRESS);
        orderRepository.save(order);
        writeLog(order, operator, OrderAction.START, operator.getDisplayName() + " 开始执行订单");
    }

    @Transactional
    public void submit(Long orderId, User operator, String finishProof) {
        submit(orderId, operator, finishProof, null);
    }

    /**
     * 提交完成。finishImage 为接单者上传的送达照片（可为空），
     * 发布者确认时能直接看到照片，核对地址是否送对。
     */
    @Transactional
    public void submit(Long orderId, User operator, String finishProof, String finishImage) {
        ServiceOrder order = getById(orderId);
        assertIsAccepter(order, operator);
        if (order.getStatus() != OrderStatus.ACCEPTED && order.getStatus() != OrderStatus.IN_PROGRESS) {
            throw new BizException("当前状态不能提交完成");
        }
        if (finishProof == null || finishProof.trim().length() < 3) {
            throw new BizException("请填写完成说明（如已放到宿舍楼下、文件已发送等）");
        }
        order.setFinishProof(finishProof.trim());
        if (finishImage != null && !finishImage.isBlank()) {
            order.setFinishImage(finishImage);
        }
        order.setStatus(OrderStatus.SUBMITTED);
        order.setSubmittedAt(LocalDateTime.now());
        orderRepository.save(order);

        writeLog(order, operator, OrderAction.SUBMIT,
                operator.getDisplayName() + " 提交完成：" + finishProof.trim()
                        + (finishImage != null && !finishImage.isBlank() ? "（附送达照片）" : ""));
    }

    @Transactional
    public void confirm(Long orderId, User publisher) {
        ServiceOrder order = getById(orderId);
        if (!order.getPublisher().getId().equals(publisher.getId())) {
            throw new BizException("只有发布者可以确认完成");
        }
        if (order.getStatus() != OrderStatus.SUBMITTED) {
            throw new BizException("接单者还没有提交完成，不能确认");
        }
        complete(order, publisher, OrderAction.CONFIRM,
                publisher.getDisplayName() + " 确认订单完成，本次交易结算");
    }

    /** 提取“完成”动作，供手动确认与超时自动确认复用 */
    private void complete(ServiceOrder order, User operator, OrderAction action, String content) {
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompletedAt(LocalDateTime.now());
        orderRepository.save(order);
        writeLog(order, operator, action, content);
    }

    /* ==================== 取消 / 逃单 ==================== */

    @Transactional
    public void cancel(Long orderId, User operator, String reason) {
        ServiceOrder order = getById(orderId);
        String why = (reason == null || reason.isBlank()) ? "未填写原因" : reason.trim();

        // 情况一：还没人接单，发布者可以直接取消
        if (order.getStatus() == OrderStatus.PENDING && order.getPublisher().getId().equals(operator.getId())) {
            order.setStatus(OrderStatus.CANCELLED);
            order.setCancelledAt(LocalDateTime.now());
            order.setCancelReason(why);
            orderRepository.save(order);
            writeLog(order, operator, OrderAction.CANCEL, "发布者取消订单：" + why);
            return;
        }

        // 情况二：已接单，接单者放弃 —— 判定为逃单，订单重新回到大厅
        if ((order.getStatus() == OrderStatus.ACCEPTED || order.getStatus() == OrderStatus.IN_PROGRESS)
                && order.getAccepter() != null
                && order.getAccepter().getId().equals(operator.getId())) {
            order.setStatus(OrderStatus.PENDING);
            order.setAccepter(null);
            order.setAcceptedAt(null);
            orderRepository.save(order);

            userService.addViolation(operator, order, ViolationType.ACCEPTER_ABANDON,
                    "接单后放弃执行（订单 " + order.getOrderNo() + "）：" + why, -10, "系统");
            writeLog(order, operator, OrderAction.VIOLATION,
                    operator.getDisplayName() + " 接单后放弃，判定为逃单：扣信用分 10 分，订单重新发布");
            return;
        }

        // 情况三：已接单，发布者反悔取消 —— 同样记违约，保护接单者时间成本
        if ((order.getStatus() == OrderStatus.ACCEPTED || order.getStatus() == OrderStatus.IN_PROGRESS)
                && order.getPublisher().getId().equals(operator.getId())) {
            order.setStatus(OrderStatus.CANCELLED);
            order.setCancelledAt(LocalDateTime.now());
            order.setCancelReason(why);
            orderRepository.save(order);

            userService.addViolation(operator, order, ViolationType.PUBLISHER_ABANDON,
                    "接单后发布者取消（订单 " + order.getOrderNo() + "）：" + why, -5, "系统");
            writeLog(order, operator, OrderAction.CANCEL,
                    "发布者在接单后取消订单：" + why + "，扣信用分 5 分");
            return;
        }

        if (order.getStatus() == OrderStatus.SUBMITTED) {
            throw new BizException("接单者已提交完成，请确认完成或联系管理员处理");
        }
        throw new BizException("当前状态无法取消该订单");
    }

    /** 管理员强制取消 */
    @Transactional
    public void adminCancel(Long orderId, User admin, String reason) {
        ServiceOrder order = getById(orderId);
        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new BizException("已完成的订单不能取消");
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelReason(reason == null ? "管理员强制取消" : reason);
        orderRepository.save(order);
        writeLog(order, admin, OrderAction.ADMIN_CANCEL,
                "管理员 " + admin.getDisplayName() + " 强制取消订单：" + order.getCancelReason());
    }

    /** 校验操作人是否为该订单接单者 */
    private void assertIsAccepter(ServiceOrder order, User operator) {
        if (order.getAccepter() == null || !order.getAccepter().getId().equals(operator.getId())) {
            throw new BizException("只有接单者可以执行该操作");
        }
    }

    /* ==================== 浏览记录 ==================== */

    /**
     * 记录一次浏览：同一用户同一订单只保留一行，累加浏览次数。
     */
    @Transactional
    public void recordBrowse(User user, ServiceOrder order) {
        if (user == null) {
            return;
        }
        BrowseHistory history = browseRepository.findByUser_IdAndOrder_Id(user.getId(), order.getId())
                .orElseGet(() -> {
                    BrowseHistory h = new BrowseHistory();
                    h.setUser(user);
                    h.setOrder(order);
                    h.setViewTimes(0);
                    return h;
                });
        history.setViewTimes(history.getViewTimes() + 1);
        history.setViewedAt(LocalDateTime.now());
        browseRepository.save(history);

        order.setViewCount(order.getViewCount() + 1);
        orderRepository.save(order);
    }

    public List<BrowseHistory> myBrowseHistory(Long userId) {
        return browseRepository.findByUser_IdOrderByViewedAtDesc(userId);
    }

    /* ==================== 评价 ==================== */

    @Transactional
    public Review addReview(Long orderId, User fromUser, int rating, String content) {
        ServiceOrder order = getById(orderId);
        if (order.getStatus() != OrderStatus.COMPLETED) {
            throw new BizException("订单完成后才能评价");
        }
        User toUser;
        if (order.getPublisher().getId().equals(fromUser.getId())) {
            toUser = order.getAccepter();
        } else if (order.getAccepter() != null && order.getAccepter().getId().equals(fromUser.getId())) {
            toUser = order.getPublisher();
        } else {
            throw new BizException("你不是该订单的参与方，不能评价");
        }
        if (toUser == null) {
            throw new BizException("对方不存在");
        }
        if (reviewRepository.findByOrder_IdAndFromUser_Id(orderId, fromUser.getId()).isPresent()) {
            throw new BizException("你已经评价过该订单了");
        }
        if (rating < 1 || rating > 5) {
            throw new BizException("评分需在 1-5 星之间");
        }
        Review review = new Review();
        review.setOrder(order);
        review.setFromUser(fromUser);
        review.setToUser(toUser);
        review.setRating(rating);
        review.setContent(content);
        return reviewRepository.save(review);
    }

    public List<Review> reviewsAbout(Long userId) {
        return reviewRepository.findByToUser_IdOrderByCreatedAtDesc(userId);
    }

    /** 某个订单下的互评（最多两条：双方各一条） */
    public List<Review> orderReviews(Long orderId) {
        return reviewRepository.findByOrder_IdOrderByCreatedAtDesc(orderId);
    }

    public Review myReviewOfOrder(Long orderId, Long userId) {
        return reviewRepository.findByOrder_IdAndFromUser_Id(orderId, userId).orElse(null);
    }

    /* ==================== 日志 ==================== */

    public void writeLog(ServiceOrder order, User operator, OrderAction action, String content) {
        OrderLog log = new OrderLog();
        log.setOrder(order);
        log.setOperator(operator);
        log.setAction(action);
        log.setContent(content);
        logRepository.save(log);
    }

    /* ==================== 定时任务使用 ==================== */

    /** 把超过截止时间仍无人接单的订单标记为超时 */
    @Transactional
    public int markTimeoutOrders() {
        List<ServiceOrder> list = orderRepository.findByStatusAndDeadlineBefore(OrderStatus.PENDING, LocalDateTime.now());
        for (ServiceOrder order : list) {
            order.setStatus(OrderStatus.TIMEOUT);
            orderRepository.save(order);
            writeLog(order, null, OrderAction.TIMEOUT,
                    "订单超过截止时间 " + TimeUtil.full(order.getDeadline()) + " 仍无人接单，自动标记为超时");
        }
        return list.size();
    }

    /** 接单者提交完成 24 小时后发布者仍未确认，系统自动确认，避免恶意拖欠 */
    @Transactional
    public int autoConfirmOrders() {
        List<ServiceOrder> list = orderRepository.findByStatusAndSubmittedAtBefore(
                OrderStatus.SUBMITTED, LocalDateTime.now().minusHours(24));
        for (ServiceOrder order : list) {
            complete(order, null, OrderAction.AUTO_CONFIRM,
                    "接单者提交已超过 24 小时，系统自动确认完成");
        }
        return list.size();
    }
}
