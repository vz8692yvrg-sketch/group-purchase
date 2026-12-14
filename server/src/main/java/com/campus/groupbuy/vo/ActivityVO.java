package com.campus.groupbuy.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ActivityVO {

    private Long id;
    private Long productId;
    private String productName;
    private String coverImg;
    /** 商品分类，首页按分类筛选与展示 */
    private String category;
    private BigDecimal originPrice;
    private BigDecimal groupPrice;
    private Integer targetCount;
    private Integer limitPerUser;
    private Integer stock;
    private Integer sold;
    private Integer status;
    /** 已付款人数（一人一单，订单数即人数）：达到 targetCount 成团，是能否提货的门槛 */
    private Integer paidCount;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 服务器当前时间（毫秒），前端据此校准限时倒计时，避免本机时钟偏差 */
    private Long serverTime;
    private String pickupPointName;
    /** 自提点 ID，居民端「只看这个自提点」的筛选用 */
    private Long pickupPointId;
    /** 发起该活动的团长（自提点绑定团长） */
    private Long leaderId;
    private String leaderName;
}
