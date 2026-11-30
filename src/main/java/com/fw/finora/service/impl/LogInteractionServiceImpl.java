package com.fw.finora.service.impl;

import com.fw.finora.DTO.filterRequest.LogInteractionFilterRequest;
import com.fw.finora.DTO.request.LogInteractionRequest;
import com.fw.finora.DTO.response.LogInteractionResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.LogInteractionUpdateRequest;
import com.fw.finora.DTO.util.LogInteractionUtilDto;
import com.fw.finora.entity.service.LogInteraction;
import com.fw.finora.exception.CustomApiException;
import com.fw.finora.helper.pagination.PaginateHelper;
import com.fw.finora.helper.specificaiton.LogInteractionSpecification;
import com.fw.finora.repository.LogInteractionRepository;
import com.fw.finora.service.LogInteractionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class LogInteractionServiceImpl implements LogInteractionService {

    private final LogInteractionRepository logInteractionRepository;
    private final LogInteractionUtilDto logInteractionUtilDto;

    @Override
    public LogInteractionResponse addLogInteraction(LogInteractionRequest request) {
        LogInteraction entity = logInteractionUtilDto.requestToEntity(request);
        logInteractionRepository.save(entity);
        return LogInteractionResponse.of(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LogInteractionResponse> getAllLogInteractions(LogInteractionFilterRequest filterRequest) {
        Pageable pageable = PaginateHelper.pageable(filterRequest.getOffset(), filterRequest.getLimit(), filterRequest.getSortBy());
        Page<LogInteraction> page = logInteractionRepository.findAll(LogInteractionSpecification.build(filterRequest), pageable);
        return new PageResponse<>(page.map(LogInteractionResponse::of));
    }

    @Override
    @Transactional(readOnly = true)
    public LogInteractionResponse getLogInteractionById(Long id) {
        return LogInteractionResponse.of(findById(id));
    }

    @Override
    public LogInteractionResponse updateLogInteraction(LogInteractionUpdateRequest updateRequest) {
        LogInteraction entity = findById(updateRequest.getId());
        logInteractionUtilDto.setUpdatedValue(entity, updateRequest);
        logInteractionRepository.save(entity);
        return LogInteractionResponse.of(entity);
    }

    @Override
    public void deleteLogInteraction(Long id) {
        LogInteraction entity = findById(id);
        entity.setDeletedAt(LocalDateTime.now());
        logInteractionRepository.save(entity);
    }

    private LogInteraction findById(Long id) {
        LogInteraction entity = logInteractionRepository.findById(id)
                .orElseThrow(() -> new CustomApiException("LogInteraction with given id " + id + " does not exist"));
        if (entity.getDeletedAt() != null) {
            throw new CustomApiException("LogInteraction with given id " + id + " does not exist");
        }
        return entity;
    }
}
