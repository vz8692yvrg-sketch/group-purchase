import { useEffect, useState } from 'react'
import { Card, Button, Tag, message, Alert, Row, Col, Progress, Select } from 'antd'
import {
  ArrowLeftOutlined, EnvironmentOutlined, ShoppingCartOutlined,
  MinusOutlined, PlusOutlined, FireFilled
} from '@ant-design/icons'
import { useParams, useNavigate } from 'react-router-dom'
import CoverImage, { coverUrlOf } from '../components/CoverImage'
import Countdown from '../components/Countdown'
import PayModal from '../components/PayModal'
import { get, post } from '../api'
import type { ActivityVO, UserCouponVO, ParticipantVO } from '../types'

interface StatusMeta {
  text: string
  color: string
}

const STATUS: Record<number, StatusMeta> = {
  0: { text: '待开始', color: 'gold' },
  1: { text: '进行中', color: 'green' },
  2: { text: '已结束', color: 'blue' },
  3: { text: '已终止', color: 'red' }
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
  // 下单后直接在当前页收款，不再把用户甩到「我的订单」里找单
  const [payOrder, setPayOrder] = useState<{ id: number; amount: number; qty: number } | null>(null)
  // 参团成员头像墙：谁在这个团里
  const [members, setMembers] = useState<ParticipantVO[]>([])

  const load = async () => {
    const d = await get<ActivityVO>('/activities/' + id)
    setData(d)
  }

  const loadMembers = async () => {
    try {
      setMembers(await get<ParticipantVO[]>('/activities/' + id + '/participants', { limit: 6 }))
    } catch {
      setMembers([])
    }
  }

  useEffect(() => {
    load()
    loadMembers()
  }, [id])

  // 拼团进行中：每 6 秒刷新一次人数与成员头像，别人参团后头像墙会自己逐个亮起来
  useEffect(() => {
    if (!data || data.status !== 1) return
    if ((data.paidCount ?? 0) >= Math.max(1, data.targetCount ?? 1)) return
    const timer = window.setInterval(() => {
      load()
      loadMembers()
    }, 6000)
    return () => window.clearInterval(timer)
  }, [id, data?.status, data?.paidCount, data?.targetCount])

  const originAmount = data ? Number((data.groupPrice * qty).toFixed(2)) : 0

  useEffect(() => {
    if (!data || data.status !== 1) return
    get<UserCouponVO[]>('/my-coupons/usable', { amount: originAmount })
      .then((list) => {
        setCoupons(list)
        // 自动带出最优惠的一张：后端按「面额降序、同额先到期」返回，第一条即最省；
        // 用户手动换过券就保留他的选择，只有券不再满足门槛时才重置
        setCouponId((prev) => {
          if (prev && list.some((x) => x.id === prev)) return prev
          return list.length > 0 ? list[0].id : undefined
        })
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
      // 下单成功立刻拉起收银台，用户在这一步就把钱付掉
      setPayOrder({ id: orderId, amount: payable, qty })
    } catch {
      // 失败提示（限购、库存不足、重复参团等）由请求拦截器统一弹出，这里只负责收尾
    } finally {
      setLoading(false)
    }
  }

  const onPaid = async () => {
    const fresh = await get<ActivityVO>('/activities/' + id)
    setData(fresh)
    loadMembers()
    const target = Math.max(1, fresh.targetCount ?? 1)
    const paid = fresh.paidCount ?? 0
    if (paid >= target) {
      message.success(`支付成功，本场已凑够 ${target} 人成团，凭核销码到自提点取货`)
    } else {
      message.success(`支付成功，已进入拼团，还差 ${target - paid} 人成团`)
    }
    setPayOrder(null)
  }

  const leavePayment = () => {
    setPayOrder(null)
    message.info('订单已保留，可在「我的订单」里继续支付')
    navigate('/orders')
  }

  if (!data) {
    return <Card className="gp-page-card" loading style={{ minHeight: 420 }} />
  }

  const meta = data.status === 1
    ? { text: '限时抢购中', color: 'gold' }
    : (STATUS[data.status] ?? STATUS[0])
  const percent = Math.min(100, Math.round((data.sold / Math.max(data.stock, 1)) * 100))
  const remain = Math.max(0, data.stock - data.sold)
  const soldOut = remain <= 0
  const running = data.status === 1
  // 限时 + 限量：进行中且还有库存才可下单，售罄即收口
  const onSale = running && !soldOut
  const notStarted = data.status === 0
  const saved = Math.max(0, Number((data.originPrice - data.groupPrice).toFixed(2)))
  const chosenCoupon = coupons.find((x) => x.id === couponId)
  const discount = chosenCoupon ? Math.min(chosenCoupon.amount, originAmount) : 0
  const payable = Math.max(0.01, Number((originAmount - discount).toFixed(2)))

  // 成团进度：一人一单，paidCount 就是真实付款人数；凑够 targetCount 才算成团
  const targetCount = Math.max(1, data.targetCount ?? 1)
  const paidCount = data.paidCount ?? 0
  const grouped = paidCount >= targetCount
  const shortage = Math.max(0, targetCount - paidCount)
  // 人头位最多摆 6 个，人数多时用「+N」汇总，避免把卡片撑爆
  const MAX_SLOTS = 6
  const slots = Math.min(targetCount, MAX_SLOTS)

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

          {/* 规则只说一次：成团门槛与未成团退款，别处不再重复 */}
          <div className="gp-rule-card">
            <div className="gp-rule-title">规则</div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">1</span>
              <span>凑够 {targetCount} 人成团，成团后统一发核销码</span>
            </div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">2</span>
              <span>到点未成团，已付款项全额退回</span>
            </div>
          </div>
        </Col>

        <Col xs={24} md={14}>
          <Card className="gp-page-card">
            <div className="gp-flash-head">
              <span className="gp-flash-tag"><FireFilled /> 限时拼团</span>
              {running && <span className="gp-flash-label">距结束</span>}
              {notStarted && <span className="gp-flash-label">距开始</span>}
              {(running || notStarted) && (
                <Countdown
                  size="lg"
                  prefix={running ? '剩' : '待开团'}
                  target={running ? data.endTime : data.startTime}
                  serverTime={data.serverTime}
                />
              )}
              {!running && !notStarted && (
                <span className="gp-flash-label">本场{meta.text}</span>
              )}
              {running && soldOut && <span className="gp-flash-label">库存已抢完</span>}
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

            {/* 成团人头位：最多摆 6 个位置，超过 6 人时最后一个格子折叠显示剩余人数 */}
            <div className="gp-join-box">
              <div className="gp-join-avatars">
                {Array.from({ length: slots }).map((_, i) => {
                  const m = members[i]
                  const isLast = i === slots - 1
                  // 成团人数超过上限：最后一个格子不摆具体头像，折叠成 +N
                  const foldCount = paidCount - (slots - 1)
                  if (isLast && targetCount > MAX_SLOTS && foldCount > 1) {
                    return (
                      <span key={i} className="gp-join-avatar" title={`共 ${paidCount} 人已付款`}>
                        +{foldCount}
                      </span>
                    )
                  }
                  const filled = i < Math.min(paidCount, slots)
                  if (filled && m) {
                    return m.avatar
                      ? <img key={i} src={m.avatar} alt={m.name} className="gp-join-avatar" />
                      : <span key={i} className="gp-join-avatar">{m.name.slice(0, 1)}</span>
                  }
                  if (filled) {
                    // 已付款但成员列表还没取到：用实心圆占位
                    return <span key={i} className="gp-join-avatar">✓</span>
                  }
                  // 还没满的位置：灰色虚位，人数超过上限时在最后一格标注还差几人
                  return (
                    <span
                      key={i}
                      className="gp-join-avatar gp-join-slot"
                      title={grouped ? '已成团' : '等待邻居加入'}
                    >
                      {isLast ? `+${shortage}` : ''}
                    </span>
                  )
                })}
              </div>
              <div className="gp-join-text">
                {grouped ? (
                  <>
                    已成团 <b>{targetCount}</b> 人，<b>凭核销码提货</b>
                  </>
                ) : paidCount > 0 ? (
                  <>
                    已参团 <b>{paidCount}</b> / {targetCount} 人，<b>还差 {shortage} 人</b>
                  </>
                ) : (
                  <>
                    还差 <b>{targetCount}</b> 人成团，来当第一个
                  </>
                )}
              </div>
            </div>

            <div style={{ marginTop: 8 }}>
              <div className="gp-info-row">
                <span className="gp-info-label">每人限购</span>
                <span className="gp-info-value">{data.limitPerUser} 件</span>
              </div>
              <div className="gp-info-row">
                <span className="gp-info-label">开团</span>
                <span className="gp-info-value">{data.startTime?.slice(0, 16).replace('T', ' ')}</span>
              </div>
              <div className="gp-info-row">
                <span className="gp-info-label">截止</span>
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
                <div className="gp-coupon-pick">
                  <span className="gp-info-label">优惠券</span>
                  <Select<number>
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
                {coupons.length > 0 && (
                  <span className="gp-section-desc">
                    已自动选最优惠券{chosenCoupon ? `，省 ¥${discount}` : ''}
                  </span>
                )}
                <Button
                  type="primary"
                  size="large"
                  icon={<ShoppingCartOutlined />}
                  loading={loading}
                  onClick={join}
                >
                  立即参团
                </Button>
              </div>
            ) : (
              <Alert
                style={{ marginTop: 18, borderRadius: 14 }}
                type="info"
                showIcon
                message={
                  soldOut && data.status === 1
                    ? '本场已抢完'
                    : notStarted
                      ? '本场未开始'
                      : `本场${meta.text}`
                }
              />
            )}
          </Card>
        </Col>
      </Row>

      {/* 收银台：下单后原地支付，不用再去订单列表找这一单 */}
      <PayModal
        open={payOrder !== null}
        order={payOrder}
        productName={data.productName}
        onPaid={onPaid}
        onClose={leavePayment}
      />
    </div>
  )
}

