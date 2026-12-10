package com.campus.groupbuy.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 分页返回结构
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {

    private long total;
    private int pages;
    private List<T> list;

    public static <T> PageResult<T> of(long total, int pages, List<T> list) {
        return new PageResult<>(total, pages, list);
    }
}
