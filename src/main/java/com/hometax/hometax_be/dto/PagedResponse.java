package com.hometax.hometax_be.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PagedResponse<T> {
    private List<T> content;
    @JsonProperty("currentPage")
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;
    private boolean last;
}
