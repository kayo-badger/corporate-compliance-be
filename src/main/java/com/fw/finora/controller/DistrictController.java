package com.fw.finora.controller;

import com.fw.finora.DTO.response.DistrictResponse;
import com.fw.finora.helper.constant.PathConstant;
import com.fw.finora.helper.constant.ResponseStatus;
import com.fw.finora.helper.constant.ServerResponse;
import com.fw.finora.service.DistrictService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.DISTRICT_APP)
public class DistrictController {

    private final DistrictService districtService;

    @GetMapping(value = PathConstant.GET, produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyAuthority('view_district', 'is_admin')")
    public ServerResponse<List<DistrictResponse>> getDistricts() {
        return ServerResponse.successfulResponse(districtService.getAllDistricts(), ResponseStatus.SUCCESS, "Districts fetched successfully");
    }
}
