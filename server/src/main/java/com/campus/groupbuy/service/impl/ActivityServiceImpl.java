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
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.PickupPointMapper;
import com.campus.groupbuy.mapper.ProductMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.ActivityCacheService;
import com.campus.groupbuy.service.ActivityService;
import com.campus.groupbuy.service.SettleService;
import com.campus.groupbuy.vo.ActivityVO;
import com.campus.groupbuy.vo.ParticipantVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityServiceImpl implements ActivityService {

    /** 单场团购的限时上限（小时） */
    private static final long MAX_LIMIT_HOURS = 24;

    private final GroupActivityMapper activityMapper;
    private final GroupOrderMapper orderMapper;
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
        if (point.getStatus() == null || point.getStatus() != 1) {
            throw new BizException(ResultCode.FORBIDDEN, "自提点已被管理员停用，无法开团");
        }
        Product product = productMapper.selectById(request.getProductId());
        if (product == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        // 价格边界：原价由管理员定义，团长只能在原价之下让利，不能高于或等于原价
        if (product.getOriginPrice() != null
                && request.getGroupPrice().compareTo(product.getOriginPrice()) >= 0) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "团购价必须低于商品原价（原价 ¥" + product.getOriginPrice() + "）");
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
        // 限时拼团：开团时间已到就直接进「进行中」，居民马上能下单，不等 30 秒扫描
        boolean startNow = !request.getStartTime().isAfter(LocalDateTime.now());
        activity.setStatus(startNow ? 1 : 0);
        activityMapper.insert(activity);
        log.info("团长开团 activityId={} pointId={} leaderId={} 立即参团={}",
                activity.getId(), point.getId(), leaderId, startNow);
        return activity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        GroupActivity activity = activityMapper.selectById(id);
        if (activity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "活动不存在");
        }
        // 权限边界：管理员可监管全平台任意活动；团长只能操作自己自提点的活动
        if (!CurrentUser.hasRole("ADMIN")) {
            Long leaderId = CurrentUser.id();
            PickupPoint point = pickupPointMapper.selectByLeader(leaderId);
            boolean isOwnerLeader = point != null && point.getId().equals(activity.getPickupPointId());
            if (!isOwnerLeader) {
                throw new BizException(ResultCode.FORBIDDEN, "只能操作自己自提点的活动");
            }
        }
        // 已结束必须由倒计时到点自动收团，不允许手动置为已结束
        if (status == 2) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "活动结束由倒计时到点自动判定，不支持手动设置");
        }
        StateMachine.assertActivity(activity.getStatus(), status);
        // 进行中 → 提前终止：已支付订单必须逐单退款、未支付订单关闭，复用结算逻辑
        if (activity.getStatus() == 1 && status == 3) {
            boolean settled = settleServiceProvider.getObject()
                    .failAndRefund(id, "活动被提前终止，系统自动退款");
            if (!settled) {
                throw new BizException(ResultCode.ILLEGAL_STATE, "状态已变更，请刷新重试");
            }
            log.info("活动提前终止 activityId={} operator={}", id, CurrentUser.id());
            return;
        }
        int rows = activityMapper.casStatus(id, activity.getStatus(), status);
        if (rows == 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "状态已变更，请刷新重试");
        }
        activityCacheService.evict(id);
        log.info("活动状态变更 activityId={} {} -> {}", id, activity.getStatus(), status);
    }

    @Override
    public List<ParticipantVO> participants(Long id, int limit) {
        List<ParticipantVO> list = orderMapper.selectParticipants(id, limit);
        // 只露姓，不给别人看全名
        list.forEach(p -> p.setName(maskName(p.getName())));
        return list;
    }

    private String maskName(String name) {
        if (name == null || name.isBlank()) {
            return "邻居";
        }
        String trimmed = name.trim();
        return trimmed.charAt(0) + "**";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int offShelfByProduct(Long productId) {
        List<GroupActivity> list = activityMapper.selectOngoingByProduct(productId);
        if (list.isEmpty()) {
            return 0;
        }
        SettleService settleService = settleServiceProvider.getObject();
        int stopped = 0;
        for (GroupActivity activity : list) {
            if (activity.getStatus() != null && activity.getStatus() == 0) {
                // 还没到开团时间：直接取消，这一场不会有人付过款
                if (activityMapper.casStatus(activity.getId(), 0, 3) > 0) {
                    activityCacheService.evict(activity.getId());
                    stopped++;
                    log.info("商品下架，取消待开始活动 activityId={} productId={}", activity.getId(), productId);
                }
                continue;
            }
            if (activity.getGrouped() != null && activity.getGrouped() == 1) {
                // 已成团：正常收团，已付款订单留在待提货，团长照样能核销
                if (settleService.finish(activity.getId())) {
                    stopped++;
                    log.info("商品下架，已成团场次收团 activityId={} productId={}", activity.getId(), productId);
                }
            } else {
                // 没成团：终止并逐单原路退款，别让居民挂着等
                if (settleService.failAndRefund(activity.getId(), "商品已下架，系统自动退款")) {
                    stopped++;
                    log.info("商品下架，未成团场次终止退款 activityId={} productId={}", activity.getId(), productId);
                }
            }
        }
        return stopped;
    }

    @Override
    public void evictCache(Long id) {
        activityCacheService.evict(id);
    }
}
