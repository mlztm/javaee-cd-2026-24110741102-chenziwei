package com.example.lab.model;

import java.util.ArrayList;
import java.util.List;

/**
 * 分页结果。Service 查好当前页数据与总数，Servlet 原样放到 request，JSP 用 EL 取。
 * 页码在构造时已做钳制：小于 1 取 1，大于总页数取总页数（空结果也返回第 1 页）。
 */
public class PageResult<T> {
    private final List<T> items;
    private final int page;
    private final int pageSize;
    private final long total;
    private final int totalPages;

    public PageResult(List<T> items, int page, int pageSize, long total) {
        this.items = items == null ? new ArrayList<T>() : items;
        this.pageSize = pageSize < 1 ? 1 : pageSize;
        this.total = total < 0 ? 0 : total;
        int pages = (int) ((this.total + this.pageSize - 1) / this.pageSize);
        this.totalPages = pages < 1 ? 1 : pages;
        if (page < 1) {
            this.page = 1;
        } else if (page > this.totalPages) {
            this.page = this.totalPages;
        } else {
            this.page = page;
        }
    }

    public List<T> getItems() {
        return items;
    }

    public int getPage() {
        return page;
    }

    public int getPageSize() {
        return pageSize;
    }

    public long getTotal() {
        return total;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public boolean isHasPrev() {
        return page > 1;
    }

    public boolean isHasNext() {
        return page < totalPages;
    }

    public int getPrevPage() {
        return page > 1 ? page - 1 : 1;
    }

    public int getNextPage() {
        return page < totalPages ? page + 1 : totalPages;
    }
}
