package com.shipshare.entity;

import com.shipshare.enums.BookingStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bookings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Unidirectional @ManyToOne keeps Container free of a @OneToMany List<Booking>.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "container_id", nullable = false, foreignKey = @ForeignKey(name = "fk_bookings_container"))
    private Container container;

    // Must be a User with role EXPORTER (enforced in the service layer later).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exporter_id", nullable = false, foreignKey = @ForeignKey(name = "fk_bookings_exporter"))
    private User exporter;

    @Column(name = "requested_cbm", nullable = false, precision = 10, scale = 2)
    private BigDecimal requestedCbm;

    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    // @Builder.Default ensures Booking.builder() defaults to PENDING instead of null.
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BookingStatus status = BookingStatus.PENDING;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Optimistic locking prevents conflicting concurrent updates (e.g. confirm vs. cancel).
    @Version
    private Long version;
}
