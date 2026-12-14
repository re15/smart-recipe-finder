package com.recipefinder.pantry;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "pantry_items")
@Getter
@Setter
@NoArgsConstructor
public class PantryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String normalized;

    @Column(name = "added_at", nullable = false)
    private Instant addedAt;

    public PantryItem(Long userId, String name, String normalized) {
        this.userId = userId;
        this.name = name;
        this.normalized = normalized;
    }

    @PrePersist
    void onCreate() {
        addedAt = Instant.now();
    }
}
