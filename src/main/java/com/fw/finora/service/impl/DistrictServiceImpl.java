package com.fw.finora.service.impl;

import com.fw.finora.DTO.response.DistrictResponse;
import com.fw.finora.repository.DistrictRepository;
import com.fw.finora.service.DistrictService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DistrictServiceImpl implements DistrictService {

    private final DistrictRepository districtRepository;

    @Override
    public List<DistrictResponse> getAllDistricts() {
        return districtRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream()
                .map(DistrictResponse::of)
                .collect(Collectors.toList());
    }
}
