package com.campus.groupbuy.service;

import com.campus.groupbuy.dto.CommissionRateRequest;
import com.campus.groupbuy.dto.PickupPointUpdateRequest;
import com.campus.groupbuy.vo.PickupPointVO;

import java.util.List;

/**
 * 自提点管理：团长维护自己的点，管理员监管全平台
 */
public interface PickupPointService {

    /** 团长查看自己绑定的自提点 */
    PickupPointVO myPoint();

    /** 团长修改自己自提点的名称与地址 */
    void updateMyPoint(PickupPointUpdateRequest request);

    /** 管理员查看全部自提点（含团长信息与佣金比例） */
    List<PickupPointVO> listAll();

    /** 管理员设置佣金比例 */
    void changeCommissionRate(Long pointId, CommissionRateRequest request);

    /** 管理员启用 / 停用自提点（停用后该点不能再开新团） */
    void changeStatus(Long pointId, Integer status);
}