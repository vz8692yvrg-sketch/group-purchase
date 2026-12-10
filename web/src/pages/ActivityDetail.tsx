import { useEffect, useState } from 'react'
import { Card, Button, Tag, message, Alert, Row, Col, Progress, Select } from 'antd'
import {
  ArrowLeftOutlined, EnvironmentOutlined, TeamOutlined, ShoppingCartOutlined,
  MinusOutlined, PlusOutlined, FireFilled, ThunderboltFilled
} from '@ant-design/icons'
import { useParams, useNavigate } from 'react-router-dom'
import CoverImage, { coverUrlOf } from '../components/CoverImage'
import Countdown from '../components/Countdown'
import { get, post } from '../api'
import type { ActivityVO, UserCouponVO } from '../types'

interface StatusMeta {
  text: string
  color: string
}

const STATUS: Record<number, StatusMeta> = {
  0: { text: '待开始', color: 'gold' },
  1: { text: '进行中', color: 'green' },
  2: { text: '已成团', color: 'blue' },
  3: { text: '已失败', color: 'red' }
}

const toneOf = (id: number) => 'tone-' + (id % 5)

export default function ActivityDetail() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const [data, setData] = useState<ActivityVO | null>(null)
  const [qty, setQty] = useState(1)
  const [loading, setLoading] = useState(false)
  // 优惠券：下单前按「团购价 × 数量」筛出可用券
  const [coupons, setCoupons] = useState<UserCouponVO[]>([])
  const [couponId, setCouponId] = useState<number | undefined>(undefined)

  const load = async () => {
    const d = await get<ActivityVO>('/activities/' + id)
    setData(d)
  }

  useEffect(() => {
    load()
  }, [id])

  const originAmount = data ? Number((data.groupPrice * qty).toFixed(2)) : 0

  useEffect(() => {
    if (!data || data.status !== 1) return
    get<UserCouponVO[]>('/my-coupons/usable', { amount: originAmount })
      .then((list) => {
        setCoupons(list)
        // 数量变了导致券不再满足门槛时，自动取消选择
        setCouponId((prev) => (prev && list.some((x) => x.id === prev) ? prev : undefined))
      })
      .catch(() => setCoupons([]))
  }, [data?.id, data?.status, originAmount])

  const join = async () => {
    setLoading(true)
    try {
      const orderId = await post<number>('/orders', {
        activityId: Number(id),
        quantity: qty,
        userCouponId: couponId
      })
      message.success('下单成功，订单号 ' + orderId + '，请到「我的订单」完成支付')
      navigate('/orders')
    } catch {
      // 失败提示（限购、库存不足、重复参团等）由请求拦截器统一弹出，这里只负责收尾
    } finally {
      setLoading(false)
    }
  }

  if (!data) {
    return <Card className="gp-page-card" loading style={{ minHeight: 420 }} />
  }

  const meta = STATUS[data.status] ?? STATUS[0]
  const percent = Math.min(100, Math.round((data.sold / Math.max(data.stock, 1)) * 100))
  const remain = Math.max(0, data.stock - data.sold)
  const onSale = data.status === 1
  const notStarted = data.status === 0
  const saved = Math.max(0, Number((data.originPrice - data.groupPrice).toFixed(2)))
  const chosenCoupon = coupons.find((x) => x.id === couponId)
  const discount = chosenCoupon ? Math.min(chosenCoupon.amount, originAmount) : 0
  const payable = Math.max(0.01, Number((originAmount - discount).toFixed(2)))

  return (
    <div>
      <Button type="text" icon={<ArrowLeftOutlined />} onClick={() => navigate('/activities')}>
        返回列表
      </Button>

      <Row gutter={[24, 24]} style={{ marginTop: 14 }}>
        <Col xs={24} md={10}>
          <div className={`gp-detail-visual ${toneOf(data.id)}`}>
            <CoverImage
              src={coverUrlOf(data)}
              alt={data.productName}
              className="gp-detail-img"
              fallback={<span className="gp-detail-char">{(data.productName ?? '鲜').slice(0, 1)}</span>}
            />
            <div className="gp-detail-caption">
              <span className="gp-detail-visual-name">{data.productName}</span>
              <Tag bordered={false} color={meta.color} style={{ margin: 0, fontWeight: 600 }}>
                {meta.text}
              </Tag>
            </div>
          </div>

          {/* 限时说明：把「限时 + 限量 + 成团」三条规则摆在页面上 */}
          <div className="gp-rule-card">
            <div className="gp-rule-title">这场拼团的规则</div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">1</span>
              <span>限时：{onSale ? '倒计时结束即截止，' : ''}到点未成团自动退款</span>
            </div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">2</span>
              <span>限量：全场仅 {data.stock} 件，当前剩 {remain} 件</span>
            </div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">3</span>
              <span>成团：满 {data.targetCount} 人付款即成团，到自提点凭码取货</span>
            </div>
          </div>
        </Col>

        <Col xs={24} md={14}>
          <Card className="gp-page-card">
            <div className="gp-flash-head">
              <span className="gp-flash-tag"><FireFilled /> 限时拼团</span>
              {onSale && <span className="gp-flash-label">距结束</span>}
              {notStarted && <span className="gp-flash-label">距开始</span>}
              {(onSale || notStarted) && (
                <Countdown
                  size="lg"
                  prefix={onSale ? '剩' : '待开团'}
                  target={onSale ? data.endTime : data.startTime}
                  serverTime={data.serverTime}
                />
              )}
              {!onSale && !notStarted && (
                <span className="gp-flash-label">本场已{meta.text}</span>
              )}
            </div>

            <h2 style={{ margin: '10px 0 0', fontSize: 24, fontWeight: 800 }}>{data.productName}</h2>
            <div className="gp-activity-meta" style={{ marginTop: 8 }}>
              <EnvironmentOutlined />
              <span>自提点：{data.pickupPointName}</span>
              {data.leaderName ? <span className="gp-section-desc">团长：{data.leaderName}</span> : null}
            </div>

            <div className="gp-price-row" style={{ margin: '18px 0 6px' }}>
              <span className="gp-detail-price"><span style={{ fontSize: 18 }}>¥</span>{data.groupPrice}</span>
              <span className="gp-detail-price-origin">原价 ¥{data.originPrice}</span>
              <span className="gp-price-unit">拼团价</span>
              {saved > 0 && <Tag color="red" bordered={false}>立省 ¥{saved}</Tag>}
            </div>

            <Progress
              percent={percent}
              strokeColor={{ '0%': '#ffb25c', '100%': '#ff5f6d' }}
              format={() => `已售 ${data.sold} / ${data.stock}`}
            />
            {onSale && remain <= 50 && (
              <div className="gp-stock-warn"><ThunderboltFilled /> 只剩 {remain} 件，拼完即止</div>
            )}

            <div style={{ marginTop: 8 }}>
              <div className="gp-info-row">
                <span className="gp-info-label"><TeamOutlined /> 成团人数</span>
                <span className="gp-info-value">{data.targetCount} 人</span>
              </div>
              <div className="gp-info-row">
                <span className="gp-info-label">每人限购</span>
                <span className="gp-info-value">{data.limitPerUser} 件</span>
              </div>
              <div className="gp-info-row">
                <span className="gp-info-label">开团时间</span>
                <span className="gp-info-value">{data.startTime?.slice(0, 16).replace('T', ' ')}</span>
              </div>
              <div className="gp-info-row">
                <span className="gp-info-label">截止时间</span>
                <span className="gp-info-value">{data.endTime?.slice(0, 16).replace('T', ' ')}</span>
              </div>
            </div>

            {onSale ? (
              <div className="gp-buy-bar">
                <span className="gp-info-label">购买数量</span>
                {/* 自写步进器：antd 的上下箭头在窄容器里被压成 1px，点不到 */}
                <div className="gp-qty">
                  <button
                    type="button"
                    className="gp-qty-btn"
                    aria-label="减少数量"
                    disabled={qty <= 1}
                    onClick={() => setQty((v) => Math.max(1, v - 1))}
                  >
                    <MinusOutlined />
                  </button>
                  <span className="gp-qty-value">{qty}</span>
                  <button
                    type="button"
                    className="gp-qty-btn"
                    aria-label="增加数量"
                    disabled={qty >= data.limitPerUser}
                    onClick={() => setQty((v) => Math.min(data.limitPerUser, v + 1))}
                  >
                    <PlusOutlined />
                  </button>
                </div>
                <span className="gp-section-desc">每人限购 {data.limitPerUser} 件</span>
                <div className="gp-coupon-pick">
                  <span className="gp-info-label">优惠券</span>
                  <Select<number>
                    allowClear
                    style={{ minWidth: 210 }}
                    placeholder={coupons.length > 0 ? `有 ${coupons.length} 张可用` : '暂无可用券'}
                    value={couponId}
                    onChange={setCouponId}
                    options={coupons.map((x) => ({
                      value: x.id,
                      label: x.name + '  -¥' + x.amount
                    }))}
                  />
                  <span className="gp-section-desc">
                    合计 <b className="gp-amount">¥{payable}</b>
                    {discount > 0 ? `（已减 ¥${discount}）` : ''}
                  </span>
                </div>
                <Button
                  type="primary"
                  size="large"
                  icon={<ShoppingCartOutlined />}
                  loading={loading}
                  onClick={join}
                >
                  立即参团
                </Button>
                <span className="gp-section-desc">下单后请到「我的订单」完成支付</span>
              </div>
            ) : (
              <Alert
                style={{ marginTop: 18, borderRadius: 14 }}
                type="info"
                showIcon
                message={
                  notStarted
                    ? '本场还没开始，到点后即可参团，可先记住截止时间'
                    : `当前活动状态为「${meta.text}」，暂不可参团`
                }
              />
            )}
          </Card>
        </Col>
      </Row>
    </div>
  )
}

