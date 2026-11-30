package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.EnquiryLogFilterRequest;
import com.fw.finora.DTO.request.EnquiryLogRequest;
import com.fw.finora.DTO.request.EnquiryLogStatusUpdateRequest;
import com.fw.finora.DTO.response.EnquiryLogResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.EnquiryLogUpdateRequest;
import com.fw.finora.DTO.util.EnquiryLogUtilDto;
import com.fw.finora.entity.service.EnquiryLog;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.EnquiryLogSpecification;
import com.fw.finora.repository.EnquiryLogRepository;
import com.fw.finora.service.EnquiryLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class EnquiryLogServiceImpl implements EnquiryLogService {

    private final EnquiryLogRepository enquiryLogRepository;
    private final EnquiryLogUtilDto enquiryLogUtilDto;

    @Override
    public EnquiryLogResponse addEnquiryLog(EnquiryLogRequest request) {
        EnquiryLog log = enquiryLogUtilDto.requestToEntity(request);
        enquiryLogRepository.save(log);
        return EnquiryLogResponse.of(log);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EnquiryLogResponse> getAllEnquiryLogs(EnquiryLogFilterRequest filterRequest) {
        Pageable page = PaginateHelper.pageable(filterRequest.getOffset(), filterRequest.getLimit(), filterRequest.getSortBy());
        Page<EnquiryLog> logs = enquiryLogRepository.findAll(EnquiryLogSpecification.build(filterRequest), page);
        return new PageResponse<>(logs.map(EnquiryLogResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public EnquiryLogResponse getEnquiryLogById(Long id) {
        return EnquiryLogResponse.of(findById(id));
    }

    @Override
    public EnquiryLogResponse updateEnquiryLog(EnquiryLogUpdateRequest updateRequest) {
        EnquiryLog log = findById(updateRequest.getId());
        enquiryLogUtilDto.setUpdatedValue(log, updateRequest);
        enquiryLogRepository.save(log);
        return EnquiryLogResponse.of(log);
    }

    @Override
    public void deleteEnquiryLog(Long id) {
        EnquiryLog log = findById(id);
        log.setDeletedAt(LocalDateTime.now());
        enquiryLogRepository.save(log);
    }

    @Override
    public EnquiryLogResponse updateEnquiryLogStatus(EnquiryLogStatusUpdateRequest statusRequest) {
        EnquiryLog log = findById(statusRequest.getId());
        log.setStatus(statusRequest.getStatus());
        enquiryLogRepository.save(log);
        return EnquiryLogResponse.of(log);
    }

    private EnquiryLog findById(Long id) {
        EnquiryLog log = enquiryLogRepository.findById(id).orElseThrow(() -> new CustomApiException("EnquiryLog with given id " + id + " does not exist"));
        if (log.getDeletedAt() != null) {
            throw new CustomApiException("EnquiryLog with given id " + id + " does not exist");
        }
        return log;
    }
}
