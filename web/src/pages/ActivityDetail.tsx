import { useEffect, useState } from 'react'
import { Card, Button, Tag, message, Alert, Row, Col, Progress, Select } from 'antd'
import {
  ArrowLeftOutlined, EnvironmentOutlined, TeamOutlined, ShoppingCartOutlined,
  MinusOutlined, PlusOutlined, FireFilled, ThunderboltFilled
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

          {/* 限时说明：把「限时 + 限量 + 自提」三条规则摆在页面上 */}
          <div className="gp-rule-card">
            <div className="gp-rule-title">这场拼团的规则</div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">1</span>
              <span>限时：倒计时内随时可参团，到点自动收团</span>
            </div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">2</span>
              <span>限量：全场仅 {data.stock} 件，当前剩 {remain} 件，抢完即止</span>
            </div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">3</span>
              <span>
                成团：凑够 {targetCount} 人即成团，成团后凭核销码到 {data.pickupPointName || '自提点'} 取货；
                没凑够之前订单只停在「拼团中」，不生成核销码
              </span>
            </div>
            <div className="gp-rule-item">
              <span className="gp-rule-no">4</span>
              <span>退款：倒计时结束仍未凑够 {targetCount} 人，已付的钱原路全额退回</span>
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
            {onSale && remain <= 50 && (
              <div className="gp-stock-warn"><ThunderboltFilled /> 只剩 {remain} 件，拼完即止</div>
            )}

            {/* 成团人头位：一共 targetCount 个位置，谁付款谁的头像就亮起来，剩下的留灰位等人 */}
            <div className="gp-join-box">
              <div className="gp-join-avatars">
                {Array.from({ length: slots }).map((_, i) => {
                  const m = members[i]
                  const filled = i < Math.min(paidCount, slots)
                  if (filled && m) {
                    return m.avatar
                      ? <img key={i} src={m.avatar} alt={m.name} className="gp-join-avatar" />
                      : <span key={i} className="gp-join-avatar">{m.name.slice(0, 1)}</span>
                  }
                  if (filled) {
                    // 已付款但列表还没取到（或超过 6 人）：用实心圆占位，颜色与头像一致
                    return <span key={i} className="gp-join-avatar">✓</span>
                  }
                  // 还没满的位置：灰色虚位，提示「这里还缺人」
                  return (
                    <span
                      key={i}
                      className="gp-join-avatar gp-join-slot"
                      title={grouped ? '已成团' : '等待邻居加入'}
                    >
                      {i === slots - 1 && targetCount > MAX_SLOTS ? `+${shortage}` : ''}
                    </span>
                  )
                })}
              </div>
              <div className="gp-join-text">
                {grouped ? (
                  <>
                    已凑够 <b>{targetCount}</b> 人成团，<b>可以提货了</b>
                    <span className="gp-join-hint">
                      {`，凭核销码到 ${data.pickupPointName || '自提点'} 取货`}
                    </span>
                  </>
                ) : paidCount > 0 ? (
                  <>
                    已参团 <b>{paidCount}</b> / {targetCount} 人，
                    <b>还差 {shortage} 人成团</b>
                    <span className="gp-join-hint">，成团后才生成核销码</span>
                  </>
                ) : (
                  <>
                    这个团还差 <b>{targetCount}</b> 人，来当第一个参团的人
                    <span className="gp-join-hint">，凑满即成团</span>
                  </>
                )}
              </div>
            </div>

            <div style={{ marginTop: 8 }}>
              <div className="gp-info-row">
                <span className="gp-info-label"><TeamOutlined /> 限量库存</span>
                <span className="gp-info-value">
                  {data.stock} 件
                  <span className="gp-section-desc">
                    （已抢 {data.sold ?? 0} 件，剩 {remain} 件）
                  </span>
                </span>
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
                    已自动为你选中最优惠的券
                    {chosenCoupon ? `「${chosenCoupon.name}」，省 ¥${discount}` : ''}，下单即抵扣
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
                <span className="gp-section-desc">
                  付款后进入拼团，凑够 {targetCount} 人即成团；成团后凭核销码取货，到点没凑够自动全额退款
                </span>
              </div>
            ) : (
              <Alert
                style={{ marginTop: 18, borderRadius: 14 }}
                type="info"
                showIcon
                message={
                  soldOut && data.status === 1
                    ? '本场已经抢完，库存清零，看看其他团购吧'
                    : notStarted
                      ? '本场还没开始，到点后即可参团，可先记住截止时间'
                      : `当前活动状态为「${meta.text}」，暂不可参团`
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

