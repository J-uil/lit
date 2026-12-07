package com.campus.order.repository;

import com.campus.order.common.Role;
import com.campus.order.common.UserStatus;
import com.campus.order.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    /** 导出数据用：全部用户按注册顺序 */
    List<User> findAllByOrderByIdAsc();

    boolean existsByUsername(String username);

    /** 信誉分排行榜：普通用户（不含管理员）按信用分由高到低，同分按注册先后 */
    @Query("""
            select u from User u
            where u.role <> :adminRole
            order by u.creditScore desc, u.id asc
            """)
    List<User> findRanking(@Param("adminRole") Role adminRole);

    long countByVerifiedTrue();

    long countByStatus(UserStatus status);

    /** 后台用户列表：支持关键字（账号/昵称/手机号）与状态筛选 */
    @Query("""
            select u from User u
            where (:kw is null or u.username like concat('%', :kw, '%')
                  or u.nickname like concat('%', :kw, '%') or u.phone like concat('%', :kw, '%'))
              and (:status is null or u.status = :status)
            order by u.createdAt desc
            """)
    Page<User> search(@Param("kw") String kw, @Param("status") UserStatus status, Pageable pageable);
}
