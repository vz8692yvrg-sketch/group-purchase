package com.campus.groupbuy.service;

import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.dto.CreateOrderRequest;
import com.campus.groupbuy.dto.OrderQuery;
import com.campus.groupbuy.vo.OrderVO;

public interface OrderService {

    Long create(CreateOrderRequest request);

    void cancel(Long orderId);

    PageResult<OrderVO> pageMine(OrderQuery query);

    OrderVO detail(Long orderId);

    PageResult<OrderVO> verifyTasks(OrderQuery query);

    /** 团长：本自提点下居民的参团订单（可按活动、状态筛选） */
    PageResult<OrderVO> pageByPoint(OrderQuery query);

    /** 管理员：全平台订单 */
    PageResult<OrderVO> pageAll(OrderQuery query);
}
