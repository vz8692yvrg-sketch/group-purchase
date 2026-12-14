/** 活动状态：0 待开始 / 1 进行中 / 2 已结束（到点收团）/ 3 已终止（提前终止并退款） */
export const ACTIVITY_STATUS: Record<number, { text: string; color: string }> = {
  0: { text: '待开始', color: 'gold' },
  1: { text: '进行中', color: 'green' },
  2: { text: '已结束', color: 'blue' },
  3: { text: '已终止', color: 'red' }
}

/** 订单状态：0 待支付 / 1 拼团中 / 2 待提货 / 3 已核销 / 4 已取消 / 5 已退款 / 6 拼团失败（待退款） */
export const ORDER_STATUS: Record<number, { text: string; color: string }> = {
  0: { text: '待支付', color: 'orange' },
  1: { text: '拼团中', color: 'gold' },
  2: { text: '待提货', color: 'green' },
  3: { text: '已核销', color: 'default' },
  4: { text: '已取消', color: 'default' },
  5: { text: '已退款', color: 'red' },
  6: { text: '拼团失败', color: 'volcano' }
}

/** 把后端返回的时间截成 "YYYY-MM-DD HH:mm" */
export function fmtTime(t?: string): string {
  return t ? t.slice(0, 16).replace('T', ' ') : '-'
}

/**
 * 统计卡片数字的样式类：按字符数降字号。
 * 6 列布局下 30px 的「¥23606.80」会撑破卡片，长金额自动缩到 24 / 19px。
 */
export function statValueClass(value: string): string {
  if (value.length >= 11) return 'gp-stat-value size-sm'
  if (value.length >= 9) return 'gp-stat-value size-md'
  return 'gp-stat-value'
}
