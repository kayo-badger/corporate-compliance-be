package com.fw.finora.service;

import com.fw.finora.DTO.filterRequest.EnquiryLogFilterRequest;
import com.fw.finora.DTO.request.EnquiryLogRequest;
import com.fw.finora.DTO.request.EnquiryLogStatusUpdateRequest;
import com.fw.finora.DTO.response.EnquiryLogResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.EnquiryLogUpdateRequest;
import jakarta.validation.Valid;

public interface EnquiryLogService {
    EnquiryLogResponse addEnquiryLog(@Valid EnquiryLogRequest request);

    PageResponse<EnquiryLogResponse> getAllEnquiryLogs(EnquiryLogFilterRequest filterRequest);

    EnquiryLogResponse getEnquiryLogById(Long id);

    EnquiryLogResponse updateEnquiryLog(@Valid EnquiryLogUpdateRequest updateRequest);

    void deleteEnquiryLog(Long id);

    EnquiryLogResponse updateEnquiryLogStatus(@Valid EnquiryLogStatusUpdateRequest statusRequest);
}
