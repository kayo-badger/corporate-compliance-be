package com.fw.finora.service.impl;

import com.fw.finora.entity.Remarks;
import com.fw.finora.repository.RemarksRepository;
import com.fw.finora.service.RemarksService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class RemarksServiceImpl implements RemarksService {
    private final RemarksRepository remarksRepository;

    @Override
    public Remarks saveRemarks(String remarks) {

        Remarks remark = Remarks.builder().remarks(remarks).build();

        return remarksRepository.save(remark);
    }
}
