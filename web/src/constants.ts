/** 活动状态：0 待开始 / 1 进行中 / 2 已成团 / 3 已失败 */
export const ACTIVITY_STATUS: Record<number, { text: string; color: string }> = {
  0: { text: '待开始', color: 'gold' },
  1: { text: '进行中', color: 'green' },
  2: { text: '已成团', color: 'blue' },
  3: { text: '已失败', color: 'red' }
}

/** 订单状态：0 待支付 / 1 待成团 / 2 待提货 / 3 已核销 / 4 已取消 / 5 已退款 */
export const ORDER_STATUS: Record<number, { text: string; color: string }> = {
  0: { text: '待支付', color: 'orange' },
  1: { text: '待成团', color: 'blue' },
  2: { text: '待提货', color: 'green' },
  3: { text: '已核销', color: 'default' },
  4: { text: '已取消', color: 'default' },
  5: { text: '已退款', color: 'red' }
}

/** 把后端返回的时间截成 "YYYY-MM-DD HH:mm" */
export function fmtTime(t?: string): string {
  return t ? t.slice(0, 16).replace('T', ' ') : '-'
}
