package com.shipshare.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "containers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Container {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Must be a User with role PROVIDER (enforced in the service layer later).
    // Kept unidirectional without @OneToMany on User to avoid accidental lazy-loads and sync bugs.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_id", nullable = false, foreignKey = @ForeignKey(name = "fk_containers_provider"))
    private User provider;

    @Column(nullable = false)
    private String origin;

    @Column(nullable = false)
    private String destination;

    @Column(name = "departure_date", nullable = false)
    private LocalDate departureDate;

    // e.g. "20FT" or "40FT"
    @Column(name = "container_type")
    private String containerType;

    @Column(name = "total_capacity_cbm", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalCapacityCbm;

    @Column(name = "available_capacity_cbm", nullable = false, precision = 10, scale = 2)
    private BigDecimal availableCapacityCbm;

    @Column(name = "price_per_cbm", nullable = false, precision = 12, scale = 2)
    private BigDecimal pricePerCbm;

    // @Builder.Default ensures Container.builder() keeps active = true instead of Java's default false.
    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Optimistic locking prevents two simultaneous bookings from overselling the same CBM space.
    @Version
    private Long version;
}
