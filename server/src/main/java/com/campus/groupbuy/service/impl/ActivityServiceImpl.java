package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.common.StateMachine;
import com.campus.groupbuy.dto.ActivityCreateRequest;
import com.campus.groupbuy.dto.ActivityQuery;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.PickupPoint;
import com.campus.groupbuy.entity.Product;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.PickupPointMapper;
import com.campus.groupbuy.mapper.ProductMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.ActivityCacheService;
import com.campus.groupbuy.service.ActivityService;
import com.campus.groupbuy.vo.ActivityVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityServiceImpl implements ActivityService {

    /** 单场团购的限时上限（小时） */
    private static final long MAX_LIMIT_HOURS = 24;

    private final GroupActivityMapper activityMapper;
    private final PickupPointMapper pickupPointMapper;
    private final ProductMapper productMapper;
    private final ActivityCacheService activityCacheService;
    /** 延迟获取，避免与 SettleService 形成构造期循环依赖 */
    private final ObjectProvider<SettleService> settleServiceProvider;

    @Override
    public PageResult<ActivityVO> page(ActivityQuery query) {
        // 团长工作台「我的团购」：只查当前团长所绑定的自提点下的活动
        if ("mine".equals(query.getScope())) {
            query.setLeaderId(CurrentUser.id());
        }
        PageHelper.startPage(query.getPageNum(), query.getPageSize());
        List<ActivityVO> list = activityMapper.pageQuery(query);
        PageInfo<ActivityVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    public ActivityVO detail(Long id) {
        ActivityVO vo = activityCacheService.get(id);
        // 限时倒计时以服务端时间为准：缓存出来的是反序列化的新对象，回填不会污染缓存
        vo.setServerTime(System.currentTimeMillis());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ActivityCreateRequest request) {
        Long leaderId = CurrentUser.id();
        PickupPoint point = pickupPointMapper.selectByLeader(leaderId);
        if (point == null) {
            throw new BizException(ResultCode.FORBIDDEN, "当前账号未绑定自提点，无法开团");
        }
        Product product = productMapper.selectById(request.getProductId());
        if (product == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        if (!request.getEndTime().isAfter(request.getStartTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "结束时间必须晚于开始时间");
        }
        // 限时规则：单场团购最长 24 小时，保证"限时"成立，不能挂成长销活动
        long hours = Duration.between(request.getStartTime(), request.getEndTime()).toHours();
        if (hours > MAX_LIMIT_HOURS) {
            throw new BizException(ResultCode.PARAM_ERROR, "单场团购最长 " + MAX_LIMIT_HOURS + " 小时");
        }
        GroupActivity activity = new GroupActivity();
        activity.setProductId(request.getProductId());
        activity.setCoverImg(request.getCoverImg());
        activity.setPickupPointId(point.getId());
        activity.setGroupPrice(request.getGroupPrice());
        activity.setTargetCount(request.getTargetCount());
        activity.setLimitPerUser(request.getLimitPerUser());
        activity.setStartTime(request.getStartTime());
        activity.setEndTime(request.getEndTime());
        activity.setStock(request.getStock());
        activity.setStatus(0);
        activityMapper.insert(activity);
        log.info("团长开团 activityId={} pointId={} leaderId={}",
                activity.getId(), point.getId(), leaderId);
        return activity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        GroupActivity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "活动不存在");
        }
        Long leaderId = CurrentUser.id();
        PickupPoint point = pickupPointMapper.selectByLeader(leaderId);
        boolean isLeader = point != null && point.getId().equals(activity.getPickupPointId());
        if (!isLeader) {
            throw new BizException(ResultCode.FORBIDDEN, "只能操作自己自提点的活动");
        }
        StateMachine.assertActivity(activity.getStatus(), status);
        int rows = activityMapper.casStatus(id, activity.getStatus(), status);
        if (rows == 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "状态已变更，请刷新重试");
        }
        activityCacheService.evict(id);
        log.info("活动状态变更 activityId={} {} -> {}", id, activity.getStatus(), status);
    }

    @Override
    public void evictCache(Long id) {
        activityCacheService.evict(id);
    }
}
