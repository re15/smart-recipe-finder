package com.recipefinder.shopping;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShoppingRepository extends JpaRepository<ShoppingItem, Long> {

    List<ShoppingItem> findByUserId(Long userId);

    Optional<ShoppingItem> findByUserIdAndNormalized(Long userId, String normalized);

    Optional<ShoppingItem> findByIdAndUserId(Long id, Long userId);
}
