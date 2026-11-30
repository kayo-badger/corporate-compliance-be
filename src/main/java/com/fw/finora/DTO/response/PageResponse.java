package com.fw.finora.DTO.response;

import lombok.Getter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

@Getter
public class PageResponse<T> {

    private final List<T> content;
    private final int pageNumber;
    private final int pageSize;
    private final long totalElements;
    private final int totalPages;
    private final boolean first;
    private final boolean last;

    public PageResponse(List<T> content, Pageable pageable, long totalElements) {
        this.content = content;
        this.pageNumber = pageable.getPageNumber();
        this.pageSize = pageable.getPageSize();
        this.totalElements = totalElements;
        this.totalPages = (int) Math.ceil((double) totalElements / pageable.getPageSize());
        this.first = pageable.getPageNumber() == 0;
        this.last = pageable.getPageNumber() >= this.totalPages - 1;
    }

    public PageResponse(Page<T> page) {
        this.content = page.getContent();
        this.pageNumber = page.getPageable().getPageNumber();
        this.pageSize = page.getPageable().getPageSize();
        this.totalElements = page.getTotalElements();
        this.totalPages = (int) Math.ceil((double) totalElements / page.getPageable().getPageSize());
        this.first = page.getPageable().getPageNumber() == 0;
        this.last = page.getPageable().getPageNumber() >= this.totalPages - 1;
    }

    public static <T> PageResponse<T> empty(Pageable pageable) {
        return new PageResponse<>(List.of(), pageable, 0);
    }

}
