package com.campus.groupbuy.common;

import java.util.Map;
import java.util.Set;

/**
 * 状态转移表：所有状态变更必须先过这里，非法跃迁直接抛 409
 */
public final class StateMachine {

    /** 团购活动：0 待开始 / 1 进行中 / 2 已结束（到点正常收团） / 3 已终止（提前终止并退款） */
    private static final Map<Integer, Set<Integer>> ACTIVITY = Map.of(
            0, Set.of(1, 3),
            1, Set.of(2, 3),
            2, Set.of(),
            3, Set.of());

    /** 团购订单：0 待支付 / 1 已支付（拼团中）/ 2 待提货 / 3 已提货 / 4 已取消 / 5 已退款 / 6 拼团失败（待退款） */
    private static final Map<Integer, Set<Integer>> ORDER = Map.of(
            0, Set.of(1, 4),
            1, Set.of(2, 5, 6),
            2, Set.of(3, 5),
            3, Set.of(),
            4, Set.of(),
            5, Set.of(),
            6, Set.of(5));

    private StateMachine() {
    }

    public static void assertActivity(Integer from, Integer to) {
        assertTransit(ACTIVITY, from, to, "活动");
    }

    public static void assertOrder(Integer from, Integer to) {
        assertTransit(ORDER, from, to, "订单");
    }

    public static boolean canActivity(Integer from, Integer to) {
        return ACTIVITY.getOrDefault(from, Set.of()).contains(to);
    }

    public static boolean canOrder(Integer from, Integer to) {
        return ORDER.getOrDefault(from, Set.of()).contains(to);
    }

    private static void assertTransit(Map<Integer, Set<Integer>> table, Integer from, Integer to, String name) {
        Set<Integer> allowed = table.get(from);
        if (allowed == null || !allowed.contains(to)) {
            throw new BizException(ResultCode.ILLEGAL_STATE,
                    name + "状态不允许从 " + from + " 变更为 " + to);
        }
    }
}
