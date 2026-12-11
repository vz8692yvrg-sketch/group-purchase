package com.campus.groupbuy.service.impl;

import com.campus.groupbuy.common.BizException;
import com.campus.groupbuy.common.PageResult;
import com.campus.groupbuy.common.ResultCode;
import com.campus.groupbuy.dto.CouponForm;
import com.campus.groupbuy.entity.Coupon;
import com.campus.groupbuy.entity.UserCoupon;
import com.campus.groupbuy.mapper.CouponMapper;
import com.campus.groupbuy.mapper.UserCouponMapper;
import com.campus.groupbuy.security.CurrentUser;
import com.campus.groupbuy.service.CouponService;
import com.campus.groupbuy.vo.CouponVO;
import com.campus.groupbuy.vo.UserCouponVO;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CouponServiceImpl implements CouponService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;

    @Override
    public List<CouponVO> listAvailable() {
        return couponMapper.listAvailable(CurrentUser.id());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void receive(Long couponId) {
        Long userId = CurrentUser.id();
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new BizException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        if (coupon.getStatus() != 1 || coupon.getEndTime().isBefore(LocalDateTime.now())) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "该券已停止发放");
        }
        // 1. 总量 CAS：领完即止，并发下不会超发
        if (couponMapper.claim(couponId) == 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "来晚了，券已被领完");
        }
        // 2. 一人一张：唯一索引兜底，重复领取直接回滚上面的 claim
        try {
            UserCoupon uc = new UserCoupon();
            uc.setCouponId(couponId);
            uc.setUserId(userId);
            userCouponMapper.insert(uc);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.DUPLICATE, "这张券你已经领过了");
        }
        log.info("领券成功 userId={} couponId={}", userId, couponId);
    }

    @Override
    public List<UserCouponVO> myCoupons(Integer status) {
        return userCouponMapper.pageMine(CurrentUser.id(), status);
    }

    @Override
    public List<UserCouponVO> usable(BigDecimal amount) {
        return userCouponMapper.listUsable(CurrentUser.id(), amount);
    }

    @Override
    public Long bestForAmount(Long userId, BigDecimal amount) {
        // 索引上已按面额降序（同额按到期时间升序），取第一条即最省的一张
        List<UserCouponVO> list = userCouponMapper.listUsable(userId, amount);
        return list.isEmpty() ? null : list.get(0).getId();
    }

    @Override
    public BigDecimal calcDiscount(Long userId, Long userCouponId, BigDecimal amount) {
        UserCoupon uc = userCouponMapper.selectById(userCouponId);
        if (uc == null || !uc.getUserId().equals(userId)) {
            throw new BizException(ResultCode.FORBIDDEN, "这张券不属于当前账号");
        }
        if (uc.getStatus() != 0) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "这张券已使用或已过期");
        }
        Coupon coupon = couponMapper.selectById(uc.getCouponId());
        if (coupon == null || coupon.getStatus() != 1) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "这张券已下架");
        }
        if (coupon.getEndTime().isBefore(LocalDateTime.now())) {
            throw new BizException(ResultCode.ILLEGAL_STATE, "这张券已过使用期限");
        }
        if (amount.compareTo(coupon.getThreshold()) < 0) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "订单满 " + coupon.getThreshold() + " 元才能使用这张券");
        }
        // 抵扣不超过订单金额本身
        return coupon.getAmount().min(amount);
    }

    @Override
    public void markUsed(Long userId, Long userCouponId, Long orderId) {
        if (userCouponMapper.markUsed(userCouponId, userId, orderId) == 0) {
            throw new BizException(ResultCode.DUPLICATE, "这张券刚被用掉了，请重新选择");
        }
    }

    @Override
    public PageResult<CouponVO> pageAdmin(String keyword, Integer status, int pageNum, int pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<CouponVO> list = couponMapper.pageList(keyword, status);
        PageInfo<CouponVO> info = new PageInfo<>(list);
        return PageResult.of(info.getTotal(), info.getPages(), info.getList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(CouponForm form) {
        assertForm(form);
        Coupon coupon = toEntity(null, form);
        couponMapper.insert(coupon);
        log.info("新增优惠券 id={} name={}", coupon.getId(), coupon.getName());
        return coupon.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, CouponForm form) {
        assertForm(form);
        Coupon exists = couponMapper.selectById(id);
        if (exists == null) {
            throw new BizException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        if (form.getTotal() != null && form.getTotal() < exists.getReceived()) {
            throw new BizException(ResultCode.PARAM_ERROR,
                    "发行总量不能小于已领取数量 " + exists.getReceived());
        }
        couponMapper.update(toEntity(id, form));
    }

    @Override
    public void changeStatus(Long id, Integer status) {
        Coupon form = couponMapper.selectById(id);
        if (form == null) {
            throw new BizException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
        form.setStatus(status == null ? 1 : status);
        couponMapper.update(form);
    }

    @Override
    public void delete(Long id) {
        if (couponMapper.deleteById(id) == 0) {
            throw new BizException(ResultCode.NOT_FOUND, "优惠券不存在");
        }
    }

    private void assertForm(CouponForm form) {
        if (form.getName() == null || form.getName().isBlank()) {
            throw new BizException(ResultCode.PARAM_ERROR, "券名称不能为空");
        }
        if (form.getAmount() == null || form.getAmount().signum() <= 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "面额必须大于 0");
        }
        if (form.getTotal() == null || form.getTotal() <= 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "发行总量必须大于 0");
        }
        if (form.getStartTime() == null || form.getEndTime() == null
                || !form.getEndTime().isAfter(form.getStartTime())) {
            throw new BizException(ResultCode.PARAM_ERROR, "结束时间必须晚于开始时间");
        }
        if (form.getThreshold() == null) {
            form.setThreshold(BigDecimal.ZERO);
        }
        if (form.getThreshold().signum() < 0) {
            throw new BizException(ResultCode.PARAM_ERROR, "使用门槛不能为负数");
        }
        if (form.getStatus() == null) {
            form.setStatus(1);
        }
    }

    private Coupon toEntity(Long id, CouponForm form) {
        Coupon coupon = new Coupon();
        coupon.setId(id);
        coupon.setName(form.getName().trim());
        coupon.setThreshold(form.getThreshold());
        coupon.setAmount(form.getAmount());
        coupon.setTotal(form.getTotal());
        coupon.setStartTime(form.getStartTime());
        coupon.setEndTime(form.getEndTime());
        coupon.setStatus(form.getStatus());
        return coupon;
    }
}
