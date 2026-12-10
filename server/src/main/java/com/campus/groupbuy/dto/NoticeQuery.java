package com.campus.groupbuy.dto;

import com.campus.groupbuy.common.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 后台公告分页查询
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class NoticeQuery extends PageQuery {

    private String keyword;
    /** 1 发布 0 下线，null 表示全部 */
    private Integer status;
}
