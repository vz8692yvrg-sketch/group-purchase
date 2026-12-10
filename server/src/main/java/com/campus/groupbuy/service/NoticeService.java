package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.dto.NoticeForm;
import com.campus.groupbuy.dto.NoticeQuery;
import com.campus.groupbuy.entity.Notice;

import java.util.List;

public interface NoticeService {

    /** 首页公告：已发布、置顶优先 */
    List<Notice> latest(int limit);

    PageResult<Notice> adminPage(NoticeQuery query);

    Long create(NoticeForm form);

    void update(Long id, NoticeForm form);

    void delete(Long id);
}
