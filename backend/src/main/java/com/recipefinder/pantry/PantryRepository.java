package com.recipefinder.pantry;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PantryRepository extends JpaRepository<PantryItem, Long> {

    List<PantryItem> findByUserIdOrderByNameAsc(Long userId);

    Optional<PantryItem> findByUserIdAndNormalized(Long userId, String normalized);

    Optional<PantryItem> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);
}
