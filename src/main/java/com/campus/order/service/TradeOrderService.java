package com.campus.order.service;

import com.campus.order.common.BizException;
import com.campus.order.common.ProductStatus;
import com.campus.order.common.Role;
import com.campus.order.common.TradeOrderStatus;
import com.campus.order.entity.Product;
import com.campus.order.entity.TradeOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.ProductRepository;
import com.campus.order.repository.TradeOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 意向订单核心业务：发起意向 → 卖家确认/拒绝 → 买家确认完成 → 取消，
 * 以及我的订单筛选、详情鉴权、超时自动取消。
 *
 * <p>状态合法性统一交由 {@link OrderStatusMachine} 校验；
 * 商品库存与并发一致性靠悲观锁 + 事务 + 数据库唯一索引兜底。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TradeOrderService {

    /** 意向单超过 48 小时未被卖家确认，系统自动取消 */
    private static final long EXPIRE_HOURS = 48L;

    private final ProductRepository productRepository;
    private final TradeOrderRepository tradeOrderRepository;
    private final OrderStatusMachine statusMachine;

    /* ==================== 商品 ==================== */

    public Product getProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new BizException("商品不存在或已下架"));
    }

    public List<Product> productsOnSale() {
        return productRepository.findByStatusOrderByCreatedAtDesc(ProductStatus.ON_SALE);
    }

    public List<Product> productsBySeller(Long sellerId) {
        return productRepository.findBySeller_IdOrderByCreatedAtDesc(sellerId);
    }

    @Transactional
    public Product publishProduct(String title, String description, java.math.BigDecimal price, User seller) {
        if (title == null || title.isBlank()) {
            throw new BizException("商品标题不能为空");
        }
        if (price == null || price.signum() <= 0) {
            throw new BizException("商品价格必须大于 0");
        }
        Product product = new Product();
        product.setProductNo(genProductNo());
        product.setTitle(title.trim());
        product.setDescription(description == null ? "" : description.trim());
        product.setPrice(price);
        product.setSeller(seller);
        product.setStatus(ProductStatus.ON_SALE);
        product.setStock(1);
        return productRepository.save(product);
    }

    /* ==================== 发起意向 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public TradeOrder createIntent(Long productId, User buyer, String message) {
        Product product = getProduct(productId);

        // 规则 1：不能购买自己的商品
        if (product.getSeller().getId().equals(buyer.getId())) {
            throw new BizException("不能对自己发布的商品发起意向");
        }
        // 规则 2：商品不是在售状态时不能下单
        if (!product.isOnSale()) {
            throw new BizException("该商品当前不在售，无法发起意向");
        }
        // 规则 3：同一买家对同一商品不能重复发起进行中的订单
        boolean duplicated = tradeOrderRepository.existsByBuyer_IdAndProduct_IdAndStatusIn(
                buyer.getId(), productId, List.of(TradeOrderStatus.INTENT, TradeOrderStatus.CONFIRMED));
        if (duplicated) {
            throw new BizException("你已对该商品发起意向，请勿重复操作");
        }

        TradeOrder order = new TradeOrder();
        order.setOrderNo(genOrderNo());
        order.setBuyer(buyer);
        order.setSeller(product.getSeller());
        order.setProduct(product);
        order.setStatus(TradeOrderStatus.INTENT);
        order.setMessage(message == null ? "" : message.trim());
        return tradeOrderRepository.save(order);
    }

    /* ==================== 卖家确认 ==================== */

    /**
     * 卖家确认意向：在同一个事务内完成
     * <ol>
     *   <li>对商品加悲观写锁（{@code @Lock(PESSIMISTIC_WRITE)}）；</li>
     *   <li>订单 INTENT → CONFIRMED；商品 ON_SALE → RESERVED；</li>
     *   <li>同一商品其他仍处于意向中的订单自动取消。</li>
     * </ol>
     * 数据库层另以 MySQL 8 生成列唯一索引兜底，阻止第二笔确认落库。
     */
    @Transactional(rollbackFor = Exception.class)
    public TradeOrder confirm(Long orderId, User seller) {
        TradeOrder order = requireOrder(orderId);
        assertSeller(order, seller);
        statusMachine.assertCanTransition(order.getStatus(), TradeOrderStatus.CONFIRMED);

        // 悲观锁锁定商品行，串行化同一商品的并发确认
        Product product = productRepository.findWithLockById(order.getProduct().getId())
                .orElseThrow(() -> new BizException("商品不存在或已下架"));

        // 商品已被其他订单预留，则本单不能再确认
        if (product.getStatus() == ProductStatus.RESERVED) {
            throw new BizException("该商品已被其他意向锁定，请选择其他商品");
        }
        if (product.getStatus() == ProductStatus.OFF_SALE) {
            throw new BizException("该商品已售出，无法确认");
        }

        // 订单确认 + 商品预留
        order.setStatus(TradeOrderStatus.CONFIRMED);
        order.setConfirmedAt(LocalDateTime.now());
        product.setStatus(ProductStatus.RESERVED);
        productRepository.save(product);

        // 同一商品其他意向单自动取消（竞态兜底）
        List<TradeOrder> others = tradeOrderRepository
                .findByProduct_IdAndStatus(product.getId(), TradeOrderStatus.INTENT);
        for (TradeOrder other : others) {
            if (other.getId().equals(order.getId())) {
                continue;
            }
            statusMachine.assertCanTransition(other.getStatus(), TradeOrderStatus.CANCELLED);
            other.setStatus(TradeOrderStatus.CANCELLED);
            other.setCancelledAt(LocalDateTime.now());
            other.setCancelReason("商品已被他人确认，本意向自动取消");
            tradeOrderRepository.save(other);
        }
        return tradeOrderRepository.save(order);
    }

    /* ==================== 卖家拒绝 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public TradeOrder reject(Long orderId, User seller, String reason) {
        TradeOrder order = requireOrder(orderId);
        assertSeller(order, seller);
        statusMachine.assertCanTransition(order.getStatus(), TradeOrderStatus.REJECTED);

        order.setStatus(TradeOrderStatus.REJECTED);
        order.setRejectedAt(LocalDateTime.now());
        order.setCancelReason(reason == null ? "" : reason.trim());
        // 拒绝不改变商品状态：仍保持在售，可继续被其他买家意向
        return tradeOrderRepository.save(order);
    }

    /* ==================== 买家确认完成 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public TradeOrder complete(Long orderId, User buyer) {
        TradeOrder order = requireOrder(orderId);
        assertBuyer(order, buyer);
        statusMachine.assertCanTransition(order.getStatus(), TradeOrderStatus.COMPLETED);

        order.setStatus(TradeOrderStatus.COMPLETED);
        order.setCompletedAt(LocalDateTime.now());

        Product product = productRepository.findById(order.getProduct().getId())
                .orElseThrow(() -> new BizException("商品不存在或已下架"));
        product.setStatus(ProductStatus.OFF_SALE);
        productRepository.save(product);
        return tradeOrderRepository.save(order);
    }

    /* ==================== 取消 ==================== */

    @Transactional(rollbackFor = Exception.class)
    public TradeOrder cancel(Long orderId, User operator, String reason) {
        TradeOrder order = requireOrder(orderId);
        assertParty(order, operator);
        statusMachine.assertCanTransition(order.getStatus(), TradeOrderStatus.CANCELLED);

        Product product = productRepository.findById(order.getProduct().getId())
                .orElseThrow(() -> new BizException("商品不存在或已下架"));

        // 成交前取消：若商品已被本单预留，恢复为在售
        if (order.getStatus() == TradeOrderStatus.CONFIRMED
                && product.getStatus() == ProductStatus.RESERVED) {
            product.setStatus(ProductStatus.ON_SALE);
            productRepository.save(product);
        }

        order.setStatus(TradeOrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelReason(reason == null || reason.isBlank() ? "用户主动取消" : reason.trim());
        return tradeOrderRepository.save(order);
    }

    /* ==================== 查询 / 鉴权 ==================== */

    public TradeOrder requireOrder(Long orderId) {
        return tradeOrderRepository.findById(orderId)
                .orElseThrow(() -> new BizException("订单不存在"));
    }

    /**
     * 详情鉴权：只有买家、卖家和管理员可以查看，其余角色无权访问。
     */
    public TradeOrder detail(Long orderId, User viewer) {
        TradeOrder order = requireOrder(orderId);
        if (!isParty(order, viewer) && viewer.getRole() != Role.ADMIN) {
            throw new BizException("无权查看该订单详情");
        }
        return order;
    }

    /**
     * 我的订单筛选：side=buyer 作为买家，side=seller 作为卖家；
     * 传空则同时返回我作为买家和卖家的订单。
     */
    public List<TradeOrder> myOrders(User user, String side) {
        boolean asBuyer = "buyer".equalsIgnoreCase(side) || (side == null || side.isBlank());
        boolean asSeller = "seller".equalsIgnoreCase(side) || (side == null || side.isBlank());
        if (asBuyer && asSeller) {
            List<TradeOrder> mine = tradeOrderRepository.findByBuyer_IdOrderByCreatedAtDesc(user.getId());
            mine.addAll(tradeOrderRepository.findBySeller_IdOrderByCreatedAtDesc(user.getId()));
            mine.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
            return mine;
        }
        return asBuyer
                ? tradeOrderRepository.findByBuyer_IdOrderByCreatedAtDesc(user.getId())
                : tradeOrderRepository.findBySeller_IdOrderByCreatedAtDesc(user.getId());
    }

    /* ==================== 定时：超时自动取消 ==================== */

    /**
     * 每 10 分钟由调度器调用：取消超过 48 小时仍处于意向中、未被卖家确认的订单。
     * 意向阶段商品尚未预留，取消后商品仍为在售，无需回退库存状态。
     *
     * @return 本次自动取消的订单数
     */
    @Transactional(rollbackFor = Exception.class)
    public int autoCancelExpiredIntents() {
        LocalDateTime deadline = LocalDateTime.now().minusHours(EXPIRE_HOURS);
        List<TradeOrder> expired = tradeOrderRepository
                .findByStatusAndCreatedAtBefore(TradeOrderStatus.INTENT, deadline);
        int count = 0;
        for (TradeOrder order : expired) {
            try {
                statusMachine.assertCanTransition(order.getStatus(), TradeOrderStatus.CANCELLED);
                order.setStatus(TradeOrderStatus.CANCELLED);
                order.setCancelledAt(LocalDateTime.now());
                order.setCancelReason("超过 " + EXPIRE_HOURS + " 小时未被卖家确认，系统自动取消");
                tradeOrderRepository.save(order);
                count++;
            } catch (BizException e) {
                log.warn("超时取消订单 {} 失败：{}", order.getOrderNo(), e.getMessage());
            }
        }
        if (count > 0) {
            log.info("定时任务：自动取消超时意向订单 {} 条", count);
        }
        return count;
    }

    /* ==================== 鉴权辅助 ==================== */

    private void assertBuyer(TradeOrder order, User user) {
        if (!order.getBuyer().getId().equals(user.getId())) {
            throw new BizException("只有买家可以执行该操作");
        }
    }

    private void assertSeller(TradeOrder order, User user) {
        if (!order.getSeller().getId().equals(user.getId())) {
            throw new BizException("只有卖家可以执行该操作");
        }
    }

    private void assertParty(TradeOrder order, User user) {
        if (!isParty(order, user)) {
            throw new BizException("只有订单买卖双方可以执行该操作");
        }
    }

    private boolean isParty(TradeOrder order, User user) {
        return order.getBuyer().getId().equals(user.getId())
                || order.getSeller().getId().equals(user.getId());
    }

    /* ==================== 编号生成 ==================== */

    private String genOrderNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "TO" + time + ThreadLocalRandom.current().nextInt(100, 999);
    }

    private String genProductNo() {
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "P" + time + ThreadLocalRandom.current().nextInt(100, 999);
    }
}
