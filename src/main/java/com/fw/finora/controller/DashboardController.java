package com.fw.finora.controller;

import com.fw.finora.DTO.response.DashboardResponse;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.DASHBOARD_APP)
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping(value = "/summary", produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('view_dashboard','is_admin')")
    public ServerResponse<DashboardResponse> getSummary() {
        return ServerResponse.successfulResponse(dashboardService.getSummary(), ResponseStatus.SUCCESS, "Dashboard counts fetched successfully");
    }
}
