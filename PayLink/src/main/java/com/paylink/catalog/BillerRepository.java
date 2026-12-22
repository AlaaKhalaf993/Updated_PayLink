package com.paylink.catalog;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for billers. */
public interface BillerRepository extends JpaRepository<BillerEntity, UUID> {

    List<BillerEntity> findByActiveTrueOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByCodeIgnoreCase(String code);
}
