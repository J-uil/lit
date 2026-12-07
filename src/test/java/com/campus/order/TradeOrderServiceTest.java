package com.campus.order;

import com.campus.order.common.BizException;
import com.campus.order.common.Gender;
import com.campus.order.common.ProductStatus;
import com.campus.order.common.Role;
import com.campus.order.common.TradeOrderStatus;
import com.campus.order.common.UserStatus;
import com.campus.order.common.UserType;
import com.campus.order.entity.Product;
import com.campus.order.entity.TradeOrder;
import com.campus.order.entity.User;
import com.campus.order.repository.ProductRepository;
import com.campus.order.repository.TradeOrderRepository;
import com.campus.order.repository.UserRepository;
import com.campus.order.service.TradeOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 意向订单模块自动测试。
 * 使用 H2 内存库 + MySQL 兼容模式，每个用例结束后事务回滚、互不影响。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:tradetest;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.open-in-view=false"
})
@Transactional
class TradeOrderServiceTest {

    @Autowired
    private TradeOrderService tradeOrderService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private TradeOrderRepository orderRepository;
    @Autowired
    private UserRepository userRepository;

    private User newUser(String username, Role role) {
        User u = new User();
        u.setUsername(username);
        u.setPassword("123456");
        u.setNickname(username);
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setGender(Gender.UNKNOWN);
        u.setUserType(UserType.PUBLISHER);
        u.setVerified(true);
        u.setCreditScore(100);
        return userRepository.save(u);
    }

    private Product newOnSaleProduct(User seller, String title) {
        return tradeOrderService.publishProduct(title, "测试商品", new BigDecimal("20.00"), seller);
    }

    /* ---------- 规则 1：不能购买自己的商品 ---------- */

    @Test
    void createIntent_cannotBuyOwnProduct() {
        User seller = newUser("seller_self", Role.STUDENT);
        Product product = newOnSaleProduct(seller, "自拍商品");

        BizException ex = assertThrows(BizException.class,
                () -> tradeOrderService.createIntent(product.getId(), seller, "我买我自己"));
        assertTrue(ex.getMessage().contains("自己"));
    }

    /* ---------- 规则 2：非在售商品不能下单 ---------- */

    @Test
    void createIntent_rejectWhenProductNotOnSale() {
        User seller = newUser("seller_off", Role.STUDENT);
        User buyer = newUser("buyer_off", Role.STUDENT);
        Product product = newOnSaleProduct(seller, "已售出商品");
        product.setStatus(ProductStatus.OFF_SALE);
        productRepository.save(product);

        BizException ex = assertThrows(BizException.class,
                () -> tradeOrderService.createIntent(product.getId(), buyer, ""));
        assertTrue(ex.getMessage().contains("不在售"));
    }

    /* ---------- 规则 3：同一买家对同一商品不能重复发起进行中订单 ---------- */

    @Test
    void createIntent_rejectDuplicateActiveOrder() {
        User seller = newUser("seller_dup", Role.STUDENT);
        User buyer = newUser("buyer_dup", Role.STUDENT);
        Product product = newOnSaleProduct(seller, "限购商品");

        tradeOrderService.createIntent(product.getId(), buyer, "第一次");
        BizException ex = assertThrows(BizException.class,
                () -> tradeOrderService.createIntent(product.getId(), buyer, "第二次"));
        assertTrue(ex.getMessage().contains("重复"));
    }

    /* ---------- 核心竞态：两个买家同时意向，卖家确认其一，另一自动取消 ---------- */

    @Test
    void confirm_winsOne_otherIntentAutoCancelled() {
        User seller = newUser("seller_race", Role.STUDENT);
        User buyerA = newUser("buyer_a", Role.STUDENT);
        User buyerB = newUser("buyer_b", Role.STUDENT);
        Product product = newOnSaleProduct(seller, "限量商品");

        TradeOrder orderA = tradeOrderService.createIntent(product.getId(), buyerA, "A 先来");
        TradeOrder orderB = tradeOrderService.createIntent(product.getId(), buyerB, "B 也来");

        // 卖家确认买家 A 的意向
        TradeOrder confirmed = tradeOrderService.confirm(orderA.getId(), seller);

        TradeOrder reloadA = orderRepository.findById(orderA.getId()).orElseThrow();
        TradeOrder reloadB = orderRepository.findById(orderB.getId()).orElseThrow();
        Product reloadProduct = productRepository.findById(product.getId()).orElseThrow();

        assertEquals(TradeOrderStatus.CONFIRMED, confirmed.getStatus());
        assertEquals(TradeOrderStatus.CONFIRMED, reloadA.getStatus());
        assertEquals(ProductStatus.RESERVED, reloadProduct.getStatus());

        // 另一笔意向被自动取消
        assertEquals(TradeOrderStatus.CANCELLED, reloadB.getStatus());
        assertNotNull(reloadB.getCancelledAt());
        assertTrue(reloadB.getCancelReason() != null && !reloadB.getCancelReason().isBlank());
    }

    /* ---------- 详情鉴权：仅买卖双方 + 管理员可见 ---------- */

    @Test
    void detail_onlyPartyOrAdminCanView() {
        User seller = newUser("seller_view", Role.STUDENT);
        User buyer = newUser("buyer_view", Role.STUDENT);
        User stranger = newUser("stranger_view", Role.STUDENT);
        User admin = newUser("admin_view", Role.ADMIN);
        Product product = newOnSaleProduct(seller, "鉴权商品");
        TradeOrder order = tradeOrderService.createIntent(product.getId(), buyer, "");

        // 陌生人无权查看
        assertThrows(BizException.class, () -> tradeOrderService.detail(order.getId(), stranger));
        // 买家、卖家、管理员可查看
        assertEquals(buyer.getId(), tradeOrderService.detail(order.getId(), buyer).getBuyer().getId());
        assertEquals(seller.getId(), tradeOrderService.detail(order.getId(), seller).getSeller().getId());
        assertNotNull(tradeOrderService.detail(order.getId(), admin));
    }

    /* ---------- 完整闭环：意向 → 确认 → 买家确认完成，商品售出 ---------- */

    @Test
    void complete_flow_marksProductOffSale() {
        User seller = newUser("seller_done", Role.STUDENT);
        User buyer = newUser("buyer_done", Role.STUDENT);
        Product product = newOnSaleProduct(seller, "成交商品");
        TradeOrder order = tradeOrderService.createIntent(product.getId(), buyer, "");

        tradeOrderService.confirm(order.getId(), seller);
        TradeOrder completed = tradeOrderService.complete(order.getId(), buyer);

        assertEquals(TradeOrderStatus.COMPLETED, completed.getStatus());
        assertNotNull(completed.getCompletedAt());
        assertEquals(ProductStatus.OFF_SALE,
                productRepository.findById(product.getId()).orElseThrow().getStatus());
    }

    /* ---------- 卖家拒绝：商品仍在售，可继续被其他买家意向 ---------- */

    @Test
    void reject_keepsProductOnSale() {
        User seller = newUser("seller_rej", Role.STUDENT);
        User buyer = newUser("buyer_rej", Role.STUDENT);
        Product product = newOnSaleProduct(seller, "被拒商品");
        TradeOrder order = tradeOrderService.createIntent(product.getId(), buyer, "");

        TradeOrder rejected = tradeOrderService.reject(order.getId(), seller, "不合适");

        assertEquals(TradeOrderStatus.REJECTED, rejected.getStatus());
        assertEquals(ProductStatus.ON_SALE,
                productRepository.findById(product.getId()).orElseThrow().getStatus());
    }

    /* ---------- 我的订单按买家 / 卖家筛选 ---------- */

    @Test
    void myOrders_filterByBuyerAndSeller() {
        User seller = newUser("seller_my", Role.STUDENT);
        User buyer = newUser("buyer_my", Role.STUDENT);
        Product product = newOnSaleProduct(seller, "筛选商品");
        tradeOrderService.createIntent(product.getId(), buyer, "");

        List<TradeOrder> asBuyer = tradeOrderService.myOrders(buyer, "buyer");
        List<TradeOrder> asSeller = tradeOrderService.myOrders(seller, "seller");

        assertEquals(1, asBuyer.size());
        assertEquals(1, asSeller.size());
        assertTrue(asBuyer.stream().allMatch(o -> o.getBuyer().getId().equals(buyer.getId())));
        assertTrue(asSeller.stream().allMatch(o -> o.getSeller().getId().equals(seller.getId())));
    }

    /* ---------- 定时：超过 48 小时未确认的意向单自动取消 ---------- */

    @Test
    void autoCancelExpiredIntents_cancelsAfter48Hours() {
        User seller = newUser("seller_exp", Role.STUDENT);
        User buyer = newUser("buyer_exp", Role.STUDENT);
        Product product = newOnSaleProduct(seller, "超时商品");
        TradeOrder order = tradeOrderService.createIntent(product.getId(), buyer, "");

        // 把意向单时间回拨到 49 小时前
        order.setCreatedAt(LocalDateTime.now().minusHours(49));
        orderRepository.save(order);

        int cancelled = tradeOrderService.autoCancelExpiredIntents();
        assertEquals(1, cancelled);

        TradeOrder reload = orderRepository.findById(order.getId()).orElseThrow();
        assertEquals(TradeOrderStatus.CANCELLED, reload.getStatus());
        assertTrue(reload.getCancelReason().contains("48"));
    }
}
