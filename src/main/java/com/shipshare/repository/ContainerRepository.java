package com.shipshare.repository;

import com.shipshare.entity.Container;
import com.shipshare.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface ContainerRepository extends JpaRepository<Container, Long>, JpaSpecificationExecutor<Container> {

    List<Container> findByProvider(User provider);

    Optional<Container> findByIdAndProvider(Long id, User provider);

    List<Container> findByProviderOrderByDepartureDateAsc(User provider);

    Optional<Container> findByIdAndActiveTrue(Long id);

    // Loads provider in the same query as containers to avoid N+1 SELECTs and LazyInitializationException.
    @Override
    @EntityGraph(attributePaths = "provider")
    Page<Container> findAll(Specification<Container> spec, Pageable pageable);
}
