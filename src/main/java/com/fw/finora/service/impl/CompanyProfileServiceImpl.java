package com.fw.finora.service.impl;

import com.fw.finora.DTO.request.CompanyProfileUpdateRequest;
import com.fw.finora.DTO.response.CompanyLicenceResponse;
import com.fw.finora.DTO.response.CompanyLocationResponse;
import com.fw.finora.DTO.response.CompanyNoteResponse;
import com.fw.finora.DTO.response.CompanyProfileResponse;
import com.fw.finora.DTO.response.CompanyStakeholderResponse;
import com.fw.finora.entity.Client;
import com.fw.finora.entity.Company;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.repository.ClientRepository;
import com.fw.finora.repository.CompanyLicenceRepository;
import com.fw.finora.repository.CompanyLocationRepository;
import com.fw.finora.repository.CompanyNoteRepository;
import com.fw.finora.repository.CompanyRepository;
import com.fw.finora.repository.CompanyStakeholderRepository;
import com.fw.finora.service.CompanyProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class CompanyProfileServiceImpl implements CompanyProfileService {

    private final CompanyRepository companyRepository;
    private final ClientRepository clientRepository;
    private final CompanyLocationRepository locationRepository;
    private final CompanyLicenceRepository licenceRepository;
    private final CompanyStakeholderRepository stakeholderRepository;
    private final CompanyNoteRepository noteRepository;

    @Override
    @Transactional(readOnly = true)
    public CompanyProfileResponse getProfile(Long companyId) {
        Company company = findCompany(companyId);
        return toAggregate(company);
    }

    @Override
    public CompanyProfileResponse updateProfile(CompanyProfileUpdateRequest request) {
        Company company = findCompany(request.getCompanyId());

        if (request.getCore() != null) {
            var core = request.getCore();
            if (core.getOwnerId() != null) {
                Client owner = clientRepository.findById(core.getOwnerId()).orElseThrow(() -> new CustomApiException("Owner with given id " + core.getOwnerId() + " does not exist"));
                if (owner.getDeletedAt() != null) throw new CustomApiException("Owner with given id " + core.getOwnerId() + " does not exist");
                company.setOwner(owner);
            }
            if (StringUtils.hasText(core.getRegisteredName())) company.setRegisteredName(core.getRegisteredName().trim());
            if (core.getCompanyType() != null) company.setCompanyType(core.getCompanyType());
            if (StringUtils.hasText(core.getRegistrationNo())) company.setRegistrationNo(core.getRegistrationNo().trim());
            if (StringUtils.hasText(core.getPan())) company.setPan(core.getPan().trim());
            if (StringUtils.hasText(core.getVat())) company.setVat(core.getVat().trim());
            if (core.getFiscalYearEnd() != null) company.setFiscalYearEnd(core.getFiscalYearEnd());
            if (core.getIncorporationDate() != null) company.setIncorporationDate(core.getIncorporationDate());
            if (StringUtils.hasText(core.getWebsiteUrl())) company.setWebsiteUrl(core.getWebsiteUrl().trim());
        }
        if (request.getContact() != null) {
            var c = request.getContact();
            if (StringUtils.hasText(c.getOfficePhone())) company.setOfficePhone(c.getOfficePhone().trim());
            if (StringUtils.hasText(c.getWhatsapp())) company.setWhatsapp(c.getWhatsapp().trim());
            if (StringUtils.hasText(c.getEmail())) company.setEmail(c.getEmail().trim());
            if (StringUtils.hasText(c.getContactPerson())) company.setContactPerson(c.getContactPerson().trim());
        }
        if (request.getRegistration() != null) {
            var r = request.getRegistration();
            if (StringUtils.hasText(r.getAuthority())) company.setRegisteringAuthority(r.getAuthority().trim());
            if (StringUtils.hasText(r.getOffice())) company.setRegisteringOffice(r.getOffice().trim());
            if (StringUtils.hasText(r.getRegistrationDateBs())) company.setRegistrationDateBs(r.getRegistrationDateBs().trim());
            if (r.getStatus() != null) company.setCompanyStatus(r.getStatus());
        }
        if (request.getTaxAndFilings() != null) {
            var t = request.getTaxAndFilings();
            if (StringUtils.hasText(t.getLastFiscalYearAudited())) company.setLastFyAudited(t.getLastFiscalYearAudited().trim());
            if (StringUtils.hasText(t.getLastAnnualReturnFiled())) company.setLastAnnualReturnFiled(t.getLastAnnualReturnFiled().trim());
        }
        if (request.getScale() != null) {
            var s = request.getScale();
            if (s.getPaidUpCapital() != null) company.setPaidUpCapital(s.getPaidUpCapital());
            if (StringUtils.hasText(s.getCurrency())) company.setCurrency(s.getCurrency().trim());
            if (s.getTurnoverBand() != null) company.setTurnoverBand(s.getTurnoverBand());
            if (s.getEmployeeBand() != null) company.setEmployeeBand(s.getEmployeeBand());
            if (s.getSocialSecurityRegistered() != null) company.setSocialSecurityRegistered(s.getSocialSecurityRegistered());
        }
        if (request.getBrand() != null) {
            var b = request.getBrand();
            if (StringUtils.hasText(b.getWebsiteUrl())) company.setWebsiteUrl(b.getWebsiteUrl().trim());
            if (StringUtils.hasText(b.getFacebookPageUrl())) company.setFacebookPageUrl(b.getFacebookPageUrl().trim());
            if (StringUtils.hasText(b.getLogoUrl())) company.setLogoUrl(b.getLogoUrl().trim());
            if (b.getBrandColors() != null) {
                if (b.getBrandColors().isEmpty()) {
                    company.setBrandColors(null);
                } else {
                    for (String c : b.getBrandColors()) {
                        if (c == null || !c.matches("^#[0-9A-Fa-f]{6}$")) {
                            throw new CustomApiException("Invalid brand color: " + c + " must be #RRGGBB");
                        }
                    }
                    company.setBrandColors(String.join(",", b.getBrandColors()));
                }
            }
        }

        companyRepository.save(company);
        return toAggregate(company);
    }

    private CompanyProfileResponse toAggregate(Company company) {
        List<CompanyLocationResponse> locs = locationRepository.findByCompanyIdAndDeletedAtIsNull(company.getId())
                .stream().map(CompanyLocationResponse::of).collect(Collectors.toList());
        List<CompanyLicenceResponse> lic = licenceRepository.findByCompanyIdAndDeletedAtIsNull(company.getId())
                .stream().map(CompanyLicenceResponse::of).collect(Collectors.toList());
        List<CompanyStakeholderResponse> st = stakeholderRepository.findByCompanyIdAndDeletedAtIsNull(company.getId())
                .stream().map(CompanyStakeholderResponse::of).collect(Collectors.toList());
        List<CompanyNoteResponse> notes = noteRepository.findByCompanyIdAndDeletedAtIsNull(company.getId())
                .stream().map(CompanyNoteResponse::of).collect(Collectors.toList());
        return CompanyProfileResponse.of(company, locs, lic, st, notes);
    }

    private Company findCompany(Long id) {
        Company c = companyRepository.findById(id).orElseThrow(() -> new CustomApiException("Company with given id " + id + " does not exist"));
        if (c.getDeletedAt() != null) throw new CustomApiException("Company with given id " + id + " does not exist");
        return c;
    }

}
