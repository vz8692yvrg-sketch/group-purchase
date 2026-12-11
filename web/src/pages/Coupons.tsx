import { useEffect, useState } from 'react'
import { Button, Card, Col, Grid, Row, Table, Tabs, Tag, message } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import { get, post } from '../api'
import { fmtTime } from '../constants'
import type { CouponVO, UserCouponVO } from '../types'

const { useBreakpoint } = Grid

const COUPON_STATUS: Record<number, { text: string; color: string }> = {
  0: { text: '未使用', color: 'green' },
  1: { text: '已使用', color: 'default' },
  2: { text: '已过期', color: 'red' }
}

export default function Coupons() {
  const screens = useBreakpoint()
  const isMobile = !screens.md
  const [available, setAvailable] = useState<CouponVO[]>([])
  const [mine, setMine] = useState<UserCouponVO[]>([])
  const [tab, setTab] = useState('0')
  const [loading, setLoading] = useState(false)

  const loadAvailable = () => {
    get<CouponVO[]>('/coupons').then(setAvailable).catch(() => setAvailable([]))
  }

  const loadMine = (status?: number) => {
    setLoading(true)
    get<UserCouponVO[]>('/my-coupons', status === undefined ? {} : { status })
      .then(setMine)
      .catch(() => setMine([]))
      .finally(() => setLoading(false))
  }

  useEffect(() => {
    loadAvailable()
    loadMine(0)
  }, [])

  const receive = async (c: CouponVO) => {
    try {
      await post<null>(`/coupons/${c.id}/receive`)
      message.success('领取成功，下单时可抵扣')
      loadAvailable()
      loadMine(tab === 'all' ? undefined : Number(tab))
    } catch {
      // 已领 / 领完 / 已下架的提示由拦截器统一弹出
    }
  }

  const onTab = (key: string) => {
    setTab(key)
    loadMine(key === 'all' ? undefined : Number(key))
  }

  const columns: ColumnsType<UserCouponVO> = [
    {
      title: '优惠券', width: 240,
      render: (_: unknown, r: UserCouponVO) => (
        <div>
          <div className="gp-prod-name">{r.name}</div>
          <div className="gp-prod-desc">
            {r.threshold > 0 ? `满 ¥${r.threshold} 可用` : '无门槛'}
          </div>
        </div>
      )
    },
    {
      title: '面额', width: 110,
      render: (_: unknown, r: UserCouponVO) => <span className="gp-amount">-¥{r.amount}</span>
    },
    {
      title: '状态', width: 110,
      render: (_: unknown, r: UserCouponVO) => {
        const meta = r.expired ? COUPON_STATUS[2] : COUPON_STATUS[r.status] ?? COUPON_STATUS[0]
        return <Tag bordered={false} color={meta.color}>{meta.text}</Tag>
      }
    },
    { title: '有效期至', width: 180, render: (_: unknown, r: UserCouponVO) => fmtTime(r.endTime) },
    {
      title: '领取时间', width: 180, render: (_: unknown, r: UserCouponVO) => fmtTime(r.receivedAt)
    }
  ]

  return (
    <div>
      <div className="gp-page-head">
        <h1 className="gp-page-title">优惠券</h1>
        <p className="gp-page-sub">先领券再参团，下单时自动抵扣；退单后券会退回账户</p>
      </div>

      <Card className="gp-page-card" title="可领取" style={{ marginBottom: 18 }}>
        {available.length === 0 ? (
          <p className="gp-section-desc">暂时没有可领取的券，留意平台活动～</p>
        ) : (
          <Row gutter={[16, 16]}>
            {available.map((c) => (
              <Col xs={24} md={12} xl={8} key={c.id}>
                <div className="gp-coupon-card">
                  <div className="gp-coupon-amt">
                    <span>¥</span>{c.amount}
                  </div>
                  <div className="gp-coupon-body">
                    <div className="gp-coupon-name">{c.name}</div>
                    <div className="gp-coupon-rule">
                      {c.threshold > 0 ? `满 ¥${c.threshold} 可用` : '无门槛，直接抵'}
                    </div>
                    <div className="gp-coupon-rule">有效期至 {fmtTime(c.endTime).slice(0, 10)}</div>
                    <div className="gp-coupon-rule">
                      剩余 {c.remain ?? c.total - c.received} / {c.total} 张
                    </div>
                  </div>
                  <Button
                    type={c.receivedFlag ? 'default' : 'primary'}
                    disabled={!!c.receivedFlag || (c.remain ?? 1) <= 0}
                    onClick={() => receive(c)}
                  >
                    {c.receivedFlag ? '已领取' : (c.remain ?? 1) <= 0 ? '已领完' : '立即领取'}
                  </Button>
                </div>
              </Col>
            ))}
          </Row>
        )}
      </Card>

      <Card className="gp-tabs-card">
        <Tabs
          activeKey={tab}
          onChange={onTab}
          items={[
            { key: '0', label: '未使用', children: renderTable() },
            { key: '1', label: '已使用', children: renderTable() },
            { key: 'all', label: '全部', children: renderTable() }
          ]}
        />
      </Card>
    </div>
  )

  function renderTable() {
    if (isMobile) {
      if (loading) return <div className="gp-mempty">加载中…</div>
      if (mine.length === 0) return <div className="gp-mempty">这里还没有券</div>
      return (
        <div style={{ padding: '4px 0 8px' }}>
          {mine.map((r) => {
            const meta = r.expired ? COUPON_STATUS[2] : COUPON_STATUS[r.status] ?? COUPON_STATUS[0]
            return (
              <div className="gp-mcard" key={r.id}>
                <div className="gp-mcard-head">
                  <span className="gp-mcard-no">{r.name}</span>
                  <Tag bordered={false} color={meta.color}>{meta.text}</Tag>
                </div>
                <div className="gp-mcard-body">
                  <div className="gp-mcard-row">
                    <span>面额 <b className="gp-mcard-price">-¥{r.amount}</b></span>
                    <span>{r.threshold > 0 ? `满 ¥${r.threshold} 可用` : '无门槛'}</span>
                  </div>
                  <div className="gp-mcard-row">
                    <span>有效期至 {fmtTime(r.endTime).slice(0, 10)}</span>
                  </div>
                </div>
              </div>
            )
          })}
        </div>
      )
    }
    return (
      <Table<UserCouponVO>
        rowKey="id"
        loading={loading}
        columns={columns}
        dataSource={mine}
        pagination={false}
        scroll={{ x: 820 }}
        locale={{ emptyText: '这里还没有券' }}
      />
    )
  }
}

