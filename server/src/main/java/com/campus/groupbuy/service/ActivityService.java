package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.dto.ActivityCreateRequest;
import com.campus.groupbuy.dto.ActivityQuery;
import com.campus.groupbuy.vo.ActivityVO;

public interface ActivityService {

    PageResult<ActivityVO> page(ActivityQuery query);

    ActivityVO detail(Long id);

    Long create(ActivityCreateRequest request);

    void changeStatus(Long id, Integer status);

    void evictCache(Long id);
}
