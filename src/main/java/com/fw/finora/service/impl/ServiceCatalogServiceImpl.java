package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.ServiceFilterRequest;
import com.fw.finora.DTO.request.ServiceRequest;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.response.ServiceResponse;
import com.fw.finora.DTO.update.ServiceUpdateRequest;
import com.fw.finora.DTO.util.ServiceUtilDto;
import com.fw.finora.entity.service.Service;
import com.fw.finora.entity.service.ServiceStatus;
import com.fw.finora.exception.ConflictException;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.exception.ValidationException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.ServiceSpecification;
import com.fw.finora.repository.ServiceRepository;
import com.fw.finora.service.ServiceCatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@org.springframework.stereotype.Service
@RequiredArgsConstructor
@Transactional
public class ServiceCatalogServiceImpl implements ServiceCatalogService {

    private final ServiceRepository serviceRepository;
    private final ServiceUtilDto serviceUtilDto;

    @Override
    public ServiceResponse addService(ServiceRequest serviceRequest) {
        String name = serviceRequest.getName().trim();
        if (serviceRepository.existsByNameIgnoreCaseAndDeletedAtIsNull(name)) {
            throw ValidationException.of("serviceName", "already in use");
        }
        Service service = serviceUtilDto.requestToEntity(serviceRequest);
        service.setName(name);
        serviceRepository.save(service);
        return ServiceResponse.of(service);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ServiceResponse> getAllServices(ServiceFilterRequest serviceFilterRequest) {
        Pageable page = PaginateHelper.pageable(serviceFilterRequest.getOffset(), serviceFilterRequest.getLimit(), serviceFilterRequest.getSortBy());
        Page<Service> services = serviceRepository.findAll(ServiceSpecification.build(serviceFilterRequest), page);
        return new PageResponse<>(services.map(ServiceResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceResponse getServiceById(Long id) {
        return ServiceResponse.of(findServiceById(id));
    }

    @Override
    public ServiceResponse updateService(ServiceUpdateRequest serviceUpdateRequest) {
        Service service = findServiceById(serviceUpdateRequest.getId());
        if (serviceUpdateRequest.getName() != null && serviceRepository.existsByNameIgnoreCaseAndDeletedAtIsNull(serviceUpdateRequest.getName().trim())) {
            if (!service.getName().equalsIgnoreCase(serviceUpdateRequest.getName().trim())) {
                throw ValidationException.of("name", "already in use");
            }
        }
        serviceUtilDto.setUpdatedValue(service, serviceUpdateRequest);
        serviceRepository.save(service);
        return ServiceResponse.of(service);
    }

    @Override
    public ServiceResponse archiveService(Long id) {
        Service service = findServiceById(id);
        service.setStatus(ServiceStatus.ARCHIVED);
        serviceRepository.save(service);
        return ServiceResponse.of(service);
    }

    @Override
    public ServiceResponse restoreService(Long id) {
        Service service = findServiceById(id);
        service.setStatus(ServiceStatus.ACTIVE);
        serviceRepository.save(service);
        return ServiceResponse.of(service);
    }

    @Override
    public void deleteService(Long id) {
        Service service = findServiceById(id);
        if (!service.getCompanyServices().isEmpty()) {
            throw new ConflictException("service_in_use: this service is attached to one or more companies, archive it instead");
        }
        service.setDeletedAt(LocalDateTime.now());
        serviceRepository.save(service);
    }

    private Service findServiceById(Long id) {
        Service service = serviceRepository.findById(id).orElseThrow(() -> new CustomApiException("Service with given id " + id + " does not exist"));
        if (service.getDeletedAt() != null) {
            throw new CustomApiException("Service with given id " + id + " does not exist");
        }
        return service;
    }
}
