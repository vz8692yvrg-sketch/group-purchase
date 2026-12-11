import { useState } from 'react'
import { Modal } from 'antd'
import { WechatOutlined, AlipayCircleFilled, CheckCircleFilled } from '@ant-design/icons'
import { get, post } from '../api'

export interface PayTarget {
  /** 订单 id */
  id: number
  /** 应付金额 */
  amount: number
  /** 购买件数，仅用于文案 */
  qty?: number
}

interface Props {
  open: boolean
  order: PayTarget | null
  productName?: string
  /** 成团目标人数，用于弹窗底部提示 */
  targetCount?: number
  /** 支付成功后的回调（刷新数据、关弹窗由调用方处理） */
  onPaid: () => void | Promise<void>
  /** 用户选择稍后支付 */
  onClose: () => void
}

/**
 * 模拟收银台：下单后原地弹出，长得像微信 / 支付宝的支付窗。
 * 走的是后端的模拟签名 + 回调，不会真实扣款。
 */
export default function PayModal({ open, order, productName, targetCount, onPaid, onClose }: Props) {
  const [method, setMethod] = useState<'wechat' | 'alipay'>('wechat')
  const [paying, setPaying] = useState(false)

  const pay = async () => {
    if (!order) return
    setPaying(true)
    try {
      const outTradeNo = 'WEB' + order.id + '_' + Date.now()
      const sign = await get<string>('/payments/sign', {
        orderId: order.id, outTradeNo, amount: order.amount
      })
      await post<null>('/payments/callback', {
        orderId: order.id, outTradeNo, amount: order.amount, sign
      })
      await onPaid()
    } finally {
      setPaying(false)
    }
  }

  return (
    <Modal
      open={open}
      footer={null}
      width={430}
      closable={!paying}
      maskClosable={false}
      className="gp-pay-modal"
      onCancel={() => {
        if (!paying) onClose()
      }}
    >
      {order && (
        <div className="gp-pay-sheet">
          <div className="gp-pay-head">
            <span className="gp-pay-title">收银台</span>
            <span className="gp-pay-sub">
              订单 GP{String(order.id).padStart(8, '0')}
              {productName ? ` · ${productName}` : ''}
              {order.qty ? ` × ${order.qty} 件` : ''}
            </span>
          </div>

          <div className="gp-pay-amount">
            <span>¥</span>{order.amount}
          </div>
          <div className="gp-pay-hint">请在 15 分钟内完成支付，超时订单自动关闭</div>

          <div className="gp-pay-methods">
            <button
              type="button"
              className={'gp-pay-method' + (method === 'wechat' ? ' on' : '')}
              onClick={() => setMethod('wechat')}
            >
              <span className="gp-pay-logo wechat"><WechatOutlined /></span>
              <span className="gp-pay-method-name">微信支付</span>
              <span className="gp-pay-check">{method === 'wechat' ? <CheckCircleFilled /> : null}</span>
            </button>
            <button
              type="button"
              className={'gp-pay-method' + (method === 'alipay' ? ' on' : '')}
              onClick={() => setMethod('alipay')}
            >
              <span className="gp-pay-logo alipay"><AlipayCircleFilled /></span>
              <span className="gp-pay-method-name">支付宝</span>
              <span className="gp-pay-check">{method === 'alipay' ? <CheckCircleFilled /> : null}</span>
            </button>
          </div>

          <button type="button" className={'gp-pay-submit ' + method} disabled={paying} onClick={pay}>
            {paying ? '支付处理中…' : `确认支付 ¥${order.amount}`}
          </button>
          <button type="button" className="gp-pay-later" disabled={paying} onClick={onClose}>
            稍后支付
          </button>

          <p className="gp-pay-tip">
            模拟支付，不会真实扣款。付款后订单进入「拼团中」
            {targetCount ? `，满 ${targetCount} 人成团才转「待提货」；到点没成团自动退款` : '，成团后才能提货'}。
          </p>
        </div>
      )}
    </Modal>
  )
}
