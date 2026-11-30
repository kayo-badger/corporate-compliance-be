package com.fw.finora.DTO.filterRequest.common;

import lombok.Data;

@Data
public class BaseFilterRequest {
    private Integer offset = 0;
    private Integer limit = 10;
    private String sortBy = "id";
    private String search = "";
    private String fromDate = "";
    private String toDate = "";
}