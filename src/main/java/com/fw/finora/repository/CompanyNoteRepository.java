package com.fw.finora.repository;

import com.fw.finora.entity.CompanyNote;

import java.util.List;

public interface CompanyNoteRepository extends AbstractRepository<CompanyNote, Long> {
    List<CompanyNote> findByCompanyIdAndDeletedAtIsNull(Long companyId);
}
