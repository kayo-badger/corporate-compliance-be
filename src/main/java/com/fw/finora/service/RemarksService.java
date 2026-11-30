package com.fw.finora.service;

import com.fw.finora.entity.Remarks;
import jakarta.validation.constraints.NotBlank;

public interface RemarksService {
    Remarks saveRemarks(@NotBlank(message = "is required") String remarks);
}
