package com.recipefinder.myrecipe;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRecipeRepository extends JpaRepository<UserRecipe, Long> {

    List<UserRecipe> findByOwnerIdOrderByTitleAsc(Long ownerId);

    Optional<UserRecipe> findByIdAndOwnerId(Long id, Long ownerId);
}
