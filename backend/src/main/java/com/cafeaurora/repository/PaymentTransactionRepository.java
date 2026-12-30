package com.cafeaurora.repository;

import com.cafeaurora.domain.PaymentTransaction;
import com.cafeaurora.domain.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, UUID> {

    @Query("select p from PaymentTransaction p join fetch p.order where p.id = :id")
    Optional<PaymentTransaction> findWithOrderById(@Param("id") UUID id);

    @Query("select p from PaymentTransaction p join fetch p.order where p.externalId = :externalId")
    Optional<PaymentTransaction> findWithOrderByExternalId(@Param("externalId") String externalId);

    Optional<PaymentTransaction> findFirstByOrderIdOrderByCreatedAtDesc(UUID orderId);

    @EntityGraph(attributePaths = {"order"})
    Page<PaymentTransaction> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"order"})
    Page<PaymentTransaction> findByStatus(PaymentStatus status, Pageable pageable);
}
