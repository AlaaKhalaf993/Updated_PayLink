package com.paylink.catalog;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for biller services. */
public interface BillerServiceRepository extends JpaRepository<BillerServiceEntity, UUID> {

    List<BillerServiceEntity> findByBillerIdAndActiveTrueOrderByNameAsc(UUID billerId);

    boolean existsByBillerIdAndNameIgnoreCase(UUID billerId, String name);

    boolean existsByCodeIgnoreCase(String code);
}
