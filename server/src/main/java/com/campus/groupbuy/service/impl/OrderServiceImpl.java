package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.common.StateMachine;
import com.campus.groupbuy.dto.CreateOrderRequest;
import com.campus.groupbuy.dto.OrderQuery;
import com.campus.groupbuy.entity.GroupActivity;
import com.campus.groupbuy.entity.GroupOrder;
import com.campus.groupbuy.entity.PickupPoint;
import com.campus.groupbuy.entity.Product;
import com.campus.groupbuy.entity.StockLog;
import com.campus.groupbuy.mapper.GroupActivityMapper;
import com.campus.groupbuy.mapper.GroupOrderMapper;
import com.campus.groupbuy.mapper.PickupPointMapper;
import com.campus.groupbuy.mapper.ProductMapper;
import com.campus.groupbuy.mapper.StockLogMapper;
import com.campus.groupbuy.mapper.UserCouponMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.ActivityCacheService;
import com.campus.groupbuy.service.CouponService;
import com.campus.groupbuy.service.OrderService;
import com.campus.groupbuy.service.RateLimitService;
import com.campus.groupbuy.service.StockService;
import com.campus.groupbuy.vo.OrderVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final GroupActivityMapper activityMapper;
    private final GroupOrderMapper orderMapper;
    private final PickupPointMapper pickupPointMapper;
    private final ProductMapper productMapper;
    private final StockLogMapper stockLogMapper;
    private final StockService stockService;
    private final RateLimitService rateLimitService;
    private final ActivityCacheService activityCacheService;
    private final CouponService couponService;
    private final UserCouponMapper userCouponMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CreateOrderRequest request) {
        Long userId = CurrentUser.id();
        int quantity = request.getQuantity();

        // 1. 接口限流：Redis + Lua 滑动窗口，超限直接 429
        if (!rateLimitService.tryAcquire(userId)) {
            throw new BizException(ResultCode.TOO_MANY_REQUESTS, "手速太快，请稍后再试");
        }

        // 2. 活动校验：下单以数据库为准（缓存只服务详情页读流量），同时校验状态与时间窗
        GroupActivity activity = activityMapper.selectById(request.getActivityId());
        if (activity == null) {
            throw new BizException(ResultCode.NOT_FOUND, "活动不存在");
        }
        assertOnSale(activity);

        // 3. 每人限购
        if (quantity > activity.getLimitPerUser()) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "每人限购 " + activity.getLimitPerUser() + " 件");
        }

        // 4. Redis 预扣：失败快速返回，不触达数据库
        long deduct = stockService.tryDeduct(activity.getId(), quantity);
        if (deduct == -1) {
            stockService.warmUp(activity.getId(), activity.getStock() - activity.getSold());
            deduct = stockService.tryDeduct(activity.getId(), quantity);
        }
        if (deduct == 0) {
            throw new BizException(ResultCode.DUPLICATE, "本场已经抢完");
        }

        // 5. 一人一单：Redis Set 先挡一层，数据库唯一索引兜底
        if (!stockService.markBuyer(activity.getId(), userId)) {
            stockService.rollback(activity.getId(), quantity);
            throw new BizException(ResultCode.DUPLICATE, "每个活动每人只能参团一次");
        }

        try {
            // 6. 数据库 CAS 兜底：库存不足时影响行数为 0
            int beforeSold = activity.getSold();
            int rows = activityMapper.deductStock(activity.getId(), quantity);
            if (rows == 0) {
                throw new BizException(ResultCode.DUPLICATE, "本场已经抢完");
            }

            // 7. 结算金额：团购价 × 数量，再抵扣优惠券
            BigDecimal origin = activity.getGroupPrice().multiply(BigDecimal.valueOf(quantity));
            // 券自动择优：前端默认替用户选中「抵扣最多」的一张，这里再兜一层，
            // 未传券 id 时也按最省自动抵扣，避免领了券忘用、白丢优惠
            Long couponId = request.getUserCouponId();
            if (couponId == null) {
                couponId = couponService.bestForAmount(userId, origin);
            }
            // 兜底：脏数据或空值一律当「没有券」，别让坏值打断下单
            if (couponId != null && couponId <= 0) {
                couponId = null;
            }
            BigDecimal discount = BigDecimal.ZERO;
            if (couponId != null) {
                discount = couponService.calcDiscount(userId, couponId, origin);
            }
            // 实付最低 0.01 元：0 元单会让支付签名和流水失去意义
            BigDecimal payable = origin.subtract(discount).max(new BigDecimal("0.01"));
            discount = origin.subtract(payable);

            GroupOrder order = new GroupOrder();
            order.setActivityId(activity.getId());
            order.setUserId(userId);
            order.setQuantity(quantity);
            order.setAmount(payable);
            order.setDiscountAmount(discount);
            order.setUserCouponId(couponId);
            order.setActiveFlag(userId);
            order.setStatus(0);
            order.setVerifyCode(generateVerifyCode());
            orderMapper.insert(order);

            // 券的占用必须在订单落库之后，失败由同一事务回滚
            if (couponId != null) {
                couponService.markUsed(userId, couponId, order.getId());
            }

            StockLog stockLog = new StockLog();
            stockLog.setActivityId(activity.getId());
            stockLog.setOrderId(order.getId());
            stockLog.setSource("DB");
            stockLog.setBeforeStock(activity.getStock() - beforeSold);
            stockLog.setAfterStock(activity.getStock() - beforeSold - quantity);
            stockLogMapper.insert(stockLog);

            activityCacheService.evict(activity.getId());
            log.info("参团下单成功 orderId={} activityId={} userId={} qty={}",
                    order.getId(), activity.getId(), userId, quantity);
            return order.getId();
        } catch (RuntimeException e) {
            // 8. 任何异常都要把 Redis 预扣和一人一单标记回滚，避免"幽灵占位"
            stockService.rollback(activity.getId(), quantity);
            stockService.unmarkBuyer(activity.getId(), userId);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long orderId) {
        Long userId = CurrentUser.id();
        GroupOrder order = orderMapper.selectById(orderId);
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权操作该订单");
        }
        StateMachine.assertOrder(order.getStatus(), 4);
        int rows = orderMapper.cancel(orderId);
        if (rows == 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "订单状态已变更，取消失败");
        }
        activityMapper.releaseStock(order.getActivityId(), order.getQuantity());
        stockService.rollback(order.getActivityId(), order.getQuantity());
        // 取消后必须撤销一人一单标记，否则用户在该活动下永远无法再次参团
        stockService.unmarkBuyer(order.getActivityId(), userId);
        // 用掉的优惠券退回，用户下次还能用
        userCouponMapper.releaseByOrder(orderId);
        activityCacheService.evict(order.getActivityId());
        log.info("订单取消 orderId={} userId={}", orderId, userId);
    }

    @Override
    public PageResult<OrderVO> pageMine(OrderQuery query) {
        Long userId = CurrentUser.id();
        PageHelper.startPage(query.getPageNum(), query.getPageSize());
        List<OrderVO> list = orderMapper.pageByUser(userId, query);
        list.forEach(this::hideVerifyCodeBeforeGroupSuccess);
        PageInfo<OrderVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    public OrderVO detail(Long orderId) {
        Long userId = CurrentUser.id();
        OrderVO vo = orderMapper.selectVoById(orderId);
        if (vo == null) {
            throw new BizException(ResultCode.NOT_FOUND, "订单不存在");
        }
        GroupOrder order = orderMapper.selectById(orderId);
        if (!order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "无权查看该订单");
        }
        hideVerifyCodeBeforeGroupSuccess(vo);
        return vo;
    }

    /**
     * 核销码只在「成团之后」才有效：订单必须已经是待提货（2）或已核销（3）。
     * 拼团中（1）、待支付（0）一律不下发，避免居民拿着一个还不能用的码去自提点。
     */
    private void hideVerifyCodeBeforeGroupSuccess(OrderVO vo) {
        Integer status = vo.getStatus();
        if (status == null || (status != 2 && status != 3)) {
            vo.setVerifyCode(null);
        }
    }

    @Override
    public PageResult<OrderVO> verifyTasks(OrderQuery query) {
        Long leaderId = CurrentUser.id();
        PickupPoint point = pickupPointMapper.selectByLeader(leaderId);
        if (point == null) {
            throw new BizException(ResultCode.FORBIDDEN, "当前账号未绑定自提点");
        }
        PageHelper.startPage(query.getPageNum(), query.getPageSize());
        List<OrderVO> list = orderMapper.pageVerifyTasks(point.getId(), query);
        PageInfo<OrderVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    public PageResult<OrderVO> pageByPoint(OrderQuery query) {
        Long leaderId = CurrentUser.id();
        PickupPoint point = pickupPointMapper.selectByLeader(leaderId);
        if (point == null) {
            throw new BizException(ResultCode.FORBIDDEN, "当前账号未绑定自提点");
        }
        PageHelper.startPage(query.getPageNum(), query.getPageSize());
        List<OrderVO> list = orderMapper.pageByPoint(point.getId(), query);
        PageInfo<OrderVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    public PageResult<OrderVO> pageAll(OrderQuery query) {
        PageHelper.startPage(query.getPageNum(), query.getPageSize());
        List<OrderVO> list = orderMapper.pageAll(query);
        PageInfo<OrderVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    /**
     * 参团校验：限时 + 限量。
     * 活动一旦进入时间窗就全程可下单，直到库存清零或倒计时结束；
     * 成团人数不限制下单，只决定「凑满才转待提货、没凑满到点全额退款」。
     */
    private void assertOnSale(GroupActivity activity) {
        LocalDateTime now = LocalDateTime.now();
        // 商品被管理员下架：从下架那一刻起就不再接单，已下的单按活动状态各自处理
        Product product = productMapper.selectById(activity.getProductId());
        if (product == null || product.getStatus() == null || product.getStatus() != 1) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "商品已下架，本场团购已停止接单");
        }
        if (activity.getStatus() != null && activity.getStatus() >= 2) {
            throw new BizException(ResultCode.ILLEGAL_STATE,
                    activity.getStatus() == 2 ? "活动已结束" : "活动已终止");
        }
        if (now.isBefore(activity.getStartTime())) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "活动尚未开始");
        }
        if (now.isAfter(activity.getEndTime())) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "活动已结束");
        }
        // 到点但定时扫描还没翻状态：就地自愈为进行中，不能让 30 秒的扫描间隔挡住居民下单
        if (activity.getStatus() != null && activity.getStatus() == 0) {
            activityMapper.casStatus(activity.getId(), 0, 1);
            activity.setStatus(1);
        }
        if (activity.getStock() - activity.getSold() <= 0) {
            throw new BizException(ResultCode.DUPLICATE, "本场已经抢完");
        }
    }

    private String generateVerifyCode() {
        return "V" + System.currentTimeMillis() % 100000000L
                + ThreadLocalRandom.current().nextInt(1000);
    }
}

