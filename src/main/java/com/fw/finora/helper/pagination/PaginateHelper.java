package com.fw.finora.helper.pagination;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Objects;

public class PaginateHelper {

    private static final Integer DEFAULT_PAGE_VALUE = 0;
    private static final Integer DEFAULT_SIZE_VALUE = 10;

    public static Pageable pageable(Integer offset, Integer limit, String sortBy) {
        return PageRequest.of(page(offset), size(limit), sort(sortBy));
    }

    private static Integer page(Integer offset) {
        try {
            if (isNegativeOrZero(offset)) {
                return DEFAULT_PAGE_VALUE;
            }
            return offset;
        } catch (NullPointerException | NumberFormatException e) {
            return DEFAULT_PAGE_VALUE;
        }
    }

    private static Integer size(Integer limit) {
        try {
            if (isNegativeOrZero(limit)) {
                return DEFAULT_SIZE_VALUE;
            }
            return limit;
        } catch (NullPointerException | NumberFormatException e) {
            return DEFAULT_SIZE_VALUE;
        }
    }

    private static Sort sort(String sortBy) {
        if (Objects.nonNull(sortBy)) {
            boolean dec = sortBy.startsWith("-");
            return dec ? Sort.by(sortBy.substring(1)).descending() : Sort.by(sortBy).ascending();
        }
        return Sort.unsorted();
    }

    private static boolean isNegativeOrZero(Integer size) {
        return size <= 0;
    }


    public static Pageable limitPageable(Integer count, String sortBy) {
        if (count == 0) {
            return Pageable.unpaged();
        }
        boolean asc = sortBy.startsWith("-");

        return asc ? PageRequest.of(0, count, Sort.by(sortBy.substring(1)).descending()) : PageRequest.of(0, count, Sort.by(sortBy));
    }

}
