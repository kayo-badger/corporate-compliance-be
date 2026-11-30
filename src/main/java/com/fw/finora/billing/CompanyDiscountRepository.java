package com.fw.finora.billing;

import com.fw.finora.repository.AbstractRepository;
import java.util.Optional;

public interface CompanyDiscountRepository extends AbstractRepository<CompanyDiscount, Long> {
    Optional<CompanyDiscount> findByCompanyId(Long companyId);
    long countByActiveTrue();
}
