package com.campus.order.repository;

import com.campus.order.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findBySeller_IdOrderByCreatedAtDesc(Long sellerId);

    List<Product> findByStatusOrderByCreatedAtDesc(com.campus.order.common.ProductStatus status);

    /**
     * 悲观写锁查询：卖家确认意向时在同一事务内锁定商品行，
     * 防止并发确认把同一商品预留给出多个买家。
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findWithLockById(@Param("id") Long id);
}
