package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.dto.ActivityCreateRequest;
import com.campus.groupbuy.dto.ActivityQuery;
import com.campus.groupbuy.vo.ActivityVO;
import com.campus.groupbuy.vo.ParticipantVO;

import java.util.List;

public interface ActivityService {

    PageResult<ActivityVO> page(ActivityQuery query);

    ActivityVO detail(Long id);

    /** 有活动的自提点清单（居民端按自提点筛选用） */
    List<com.campus.groupbuy.vo.PickupPointOptionVO> pointOptions();

    /** 已参团成员（脱敏昵称 + 头像），详情页「谁在这个团里」用 */
    List<ParticipantVO> participants(Long id, int limit);

    Long create(ActivityCreateRequest request);

    void changeStatus(Long id, Integer status);

    /**
     * 商品下架时统一收口：待开始的团直接取消，进行中的团——
     * 已成团的正常收团（订单保持待提货，可继续核销），没成团的终止并逐单退款。
     *
     * @return 处理掉的活动场次
     */
    int offShelfByProduct(Long productId);

    void evictCache(Long id);
}
