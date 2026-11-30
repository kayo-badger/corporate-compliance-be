package com.fw.finora.controller;

import com.fw.finora.DTO.filterRequest.EnquiryLogFilterRequest;
import com.fw.finora.DTO.request.EnquiryLogRequest;
import com.fw.finora.DTO.request.EnquiryLogStatusUpdateRequest;
import com.fw.finora.DTO.response.EnquiryLogResponse;
import com.fw.finora.DTO.response.PageResponse;
import com.fw.finora.DTO.update.EnquiryLogUpdateRequest;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.EnquiryLogService;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.ENQUIRY_LOG_APP)
public class EnquiryLogController {

    private final EnquiryLogService enquiryLogService;

    @PostMapping(value = PathConstant.ADD, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_enquiry_log', 'is_admin')")
    public ServerResponse<EnquiryLogResponse> addEnquiryLog(@Valid @RequestBody EnquiryLogRequest request) {
        return ServerResponse.successfulResponse(enquiryLogService.addEnquiryLog(request), ResponseStatus.CREATED, "Enquiry log created successfully");
    }

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_enquiry_log','delete_enquiry_log','update_enquiry_log','view_enquiry_log', 'is_admin')")
    public ServerResponse<PageResponse<EnquiryLogResponse>> getEnquiryLogs(@ModelAttribute EnquiryLogFilterRequest filterRequest) {
        return ServerResponse.successfulResponse(enquiryLogService.getAllEnquiryLogs(filterRequest), ResponseStatus.SUCCESS, "Enquiry logs fetched successfully");
    }

    @GetMapping(value = PathConstant.GET + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('add_enquiry_log','delete_enquiry_log','update_enquiry_log','view_enquiry_log', 'is_admin')")
    public ServerResponse<EnquiryLogResponse> getEnquiryLogById(@PathVariable("id") Long id) {
        return ServerResponse.successfulResponse(enquiryLogService.getEnquiryLogById(id), ResponseStatus.SUCCESS, "Enquiry log fetched successfully");
    }

    @PatchMapping(value = PathConstant.UPDATE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_enquiry_log', 'is_admin')")
    public ServerResponse<EnquiryLogResponse> updateEnquiryLog(@Valid @RequestBody EnquiryLogUpdateRequest updateRequest) {
        return ServerResponse.successfulResponse(enquiryLogService.updateEnquiryLog(updateRequest), ResponseStatus.SUCCESS, "Enquiry log updated successfully");
    }

    @DeleteMapping(value = PathConstant.DELETE + PathConstant.ID, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('delete_enquiry_log', 'is_admin')")
    public ServerResponse<Void> deleteEnquiryLog(@PathVariable("id") Long id) {
        enquiryLogService.deleteEnquiryLog(id);
        return ServerResponse.successfulResponse(null, ResponseStatus.SUCCESS, "Enquiry log deleted successfully");
    }

    @PatchMapping(value = PathConstant.STATUS, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('update_enquiry_log', 'is_admin')")
    public ServerResponse<EnquiryLogResponse> updateEnquiryLogStatus(@Valid @RequestBody EnquiryLogStatusUpdateRequest statusRequest) {
        return ServerResponse.successfulResponse(enquiryLogService.updateEnquiryLogStatus(statusRequest), ResponseStatus.SUCCESS, "Enquiry log status updated successfully");
    }
}
