package com.fw.finora.repository;

import com.fw.finora.entity.CompanyStakeholder;
import com.fw.finora.entity.StakeholderRole;

import java.util.List;

public interface CompanyStakeholderRepository extends AbstractRepository<CompanyStakeholder, Long> {
    List<CompanyStakeholder> findByCompanyIdAndDeletedAtIsNull(Long companyId);

    boolean existsByCompanyIdAndClientIdAndRoleAndDeletedAtIsNull(Long companyId, Long clientId, StakeholderRole role);
}
