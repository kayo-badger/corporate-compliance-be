package com.fw.finora.DTO.filterRequest;

import lombok.Data;

@Data
public class PermissionCategoryFilterRequest {
    private Long id;
    private String search = "";
}
