package com.example.kalyan_kosh_api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

public class PageResponse<T> {
    private List<T> content;
    private int page;        // Changed from pageNumber to match Spring Data Page
    private int size;        // Changed from pageSize to match Spring Data Page
    private long totalElements;
    private int totalPages;
    private boolean last;
    private boolean first;

    // Optional status counts for the public Jivandan members listing.
    private Long activeCount;
    private Long inactiveCount;

    public PageResponse() {}

    // Updated constructor to match Spring Data Page naming
    public PageResponse(List<T> content, int page, int size,
                        long totalElements, int totalPages, boolean last, boolean first) {
        this.content = content;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = totalPages;
        this.last = last;
        this.first = first;
    }

    // Getters and Setters
    public List<T> getContent() { return content; }
    public void setContent(List<T> content) { this.content = content; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }

    public long getTotalElements() { return totalElements; }
    public void setTotalElements(long totalElements) { this.totalElements = totalElements; }

    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }

    public boolean isLast() { return last; }
    public void setLast(boolean last) { this.last = last; }

    public boolean isFirst() { return first; }
    public void setFirst(boolean first) { this.first = first; }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public Long getActiveCount() { return activeCount; }
    public void setActiveCount(Long activeCount) { this.activeCount = activeCount; }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public Long getInactiveCount() { return inactiveCount; }
    public void setInactiveCount(Long inactiveCount) { this.inactiveCount = inactiveCount; }
}
