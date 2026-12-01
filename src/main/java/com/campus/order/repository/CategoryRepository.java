package com.campus.order.repository;

import com.campus.order.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByOrderBySortOrderAsc();

    List<Category> findAllByEnabledTrueOrderBySortOrderAsc();

    Optional<Category> findByName(String name);
}
