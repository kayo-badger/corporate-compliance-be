package com.fw.finora.DTO.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceReorderRequest {

    @NotEmpty(message = "orderedIds must not be empty")
    @JsonAlias({"ordered_ids"})
    private List<Long> orderedIds;
}
