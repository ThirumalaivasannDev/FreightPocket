package com.shipshare.repository;

import com.shipshare.entity.Booking;
import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import com.shipshare.enums.BookingStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByExporter(User exporter);

    List<Booking> findByContainerProvider(User provider);

    boolean existsByContainer(Container container);

    @EntityGraph(attributePaths = {"container", "container.provider"})
    List<Booking> findByExporterOrderByCreatedAtDesc(User exporter);

    @EntityGraph(attributePaths = {"container", "exporter"})
    List<Booking> findByContainerProviderOrderByCreatedAtDesc(User provider);

    Optional<Booking> findByIdAndExporter(Long id, User exporter);

    Optional<Booking> findByIdAndContainerProvider(Long id, User provider);

    boolean existsByContainerAndExporterAndStatusIn(Container container,
                                                    User exporter,
                                                    Collection<BookingStatus> statuses);
}
