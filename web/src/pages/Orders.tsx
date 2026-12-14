import { useEffect, useState } from 'react'
import { Card, Table, Tag, Button, Space, message, Modal, Descriptions, Input, Grid, Pagination } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import { get, post } from '../api'
import PayModal from '../components/PayModal'
import type { OrderDetailVO, OrderVO, PageQuery, PageResult } from '../types'
import { fmtTime } from '../constants'

/** 手机（<768px）把订单表格换成卡片，避免关键字段要横滑才看得到 */
const { useBreakpoint } = Grid

interface StatusMeta {
  text: string
  color: string
}

const REFUND_STATUS: Record<number, StatusMeta> = {
  0: { text: '售后待审核', color: 'gold' },
  1: { text: '退款已通过', color: 'red' },
  2: { text: '售后被驳回', color: 'default' }
}

const STATUS: Record<number, StatusMeta> = {
  0: { text: '待支付', color: 'orange' },
  1: { text: '已支付', color: 'gold' },
  2: { text: '待提货', color: 'green' },
  3: { text: '已核销', color: 'default' },
  4: { text: '已取消', color: 'default' },
  5: { text: '已退款', color: 'red' }
}

export default function Orders() {
  const screens = useBreakpoint()
  const isMobile = !screens.md
  const [rows, setRows] = useState<OrderVO[]>([])
  const [total, setTotal] = useState(0)
  const [loading, setLoading] = useState(false)
  const [page, setPage] = useState<PageQuery>({ pageNum: 1, pageSize: 8 })
  const [detail, setDetail] = useState<OrderDetailVO | null>(null)
  // 待支付订单：点「去支付」拉起同一个收银台弹窗
  const [payTarget, setPayTarget] = useState<{ id: number; amount: number; qty?: number; name?: string } | null>(null)
  // 售后申请
  const [refunding, setRefunding] = useState<OrderVO | null>(null)
  const [reason, setReason] = useState('')
  const [submitting, setSubmitting] = useState(false)

  const load = async (p: PageQuery) => {
    setLoading(true)
    try {
      const data = await get<PageResult<OrderVO>>('/orders', { ...p })
      setRows(data.list ?? [])
      setTotal(data.total ?? 0)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load(page)
  }, [page])

  const pay = async (row: OrderVO) => {
    setPayTarget({ id: row.id, amount: row.amount, qty: row.quantity, name: row.productName })
  }

  const onPaid = async () => {
    message.success('支付成功，已进入拼团，凑够人数成团后才有核销码')
    setPayTarget(null)
    await load(page)
  }

  const cancel = async (row: OrderVO) => {
    await post<null>(`/orders/${row.id}/cancel`)
    message.success('订单已取消，库存已回补')
    load(page)
  }

  const submitRefund = async () => {
    if (!refunding) return
    if (!reason.trim()) {
      message.warning('请填写申请原因')
      return
    }
    setSubmitting(true)
    try {
      await post<number>('/refunds', { orderId: refunding.id, reason: reason.trim() })
      message.success('售后申请已提交，等待管理员审核')
      setRefunding(null)
      setReason('')
      load(page)
    } finally {
      setSubmitting(false)
    }
  }

  const show = async (row: OrderVO) => {
    const d = await get<OrderDetailVO>('/orders/' + row.id)
    setDetail(d)
  }

  const columns: ColumnsType<OrderVO> = [
    {
      title: '订单号', dataIndex: 'orderNo', width: 150,
      render: (v: string) => <span style={{ color: '#6b7a8c', fontFamily: 'Consolas, monospace' }}>{v}</span>
    },
    { title: '商品', dataIndex: 'productName', width: 150 },
    { title: '数量', dataIndex: 'quantity', width: 70 },
    {
      title: '实付', dataIndex: 'amount', width: 130,
      render: (v: number, r: OrderVO) => (
        <div>
          <span className="gp-amount">¥{v}</span>
          {r.discountAmount != null && r.discountAmount > 0 ? (
            <div className="gp-prod-desc">已减 ¥{r.discountAmount}</div>
          ) : null}
        </div>
      )
    },
    {
      title: '状态', width: 120,
      render: (_: unknown, r: OrderVO) => {
        const meta = STATUS[r.status] ?? STATUS[0]
        const refund = r.refundStatus != null ? REFUND_STATUS[r.refundStatus] : null
        return (
          <Space direction="vertical" size={2}>
            <Tag color={meta.color}>{meta.text}</Tag>
            {refund ? <Tag bordered={false} color={refund.color}>{refund.text}</Tag> : null}
          </Space>
        )
      }
    },
    { title: '下单时间', width: 160, render: (_: unknown, r: OrderVO) => fmtTime(r.createdAt) },
    {
      title: '操作', width: 240, fixed: 'right',
      render: (_: unknown, r: OrderVO) => (
        <Space>
          <Button type="link" size="small" onClick={() => show(r)}>详情</Button>
          {r.status === 0 && (
            <Button type="primary" size="small" onClick={() => pay(r)}>去支付</Button>
          )}
          {r.status === 0 && (
            <Button type="link" size="small" danger onClick={() => cancel(r)}>取消</Button>
          )}
          {(r.status === 1 || r.status === 2) && (r.refundStatus === null || r.refundStatus === undefined) && (
            <Button
              type="link"
              size="small"
              danger
              onClick={() => {
                setRefunding(r)
                setReason('')
              }}
            >
              申请售后
            </Button>
          )}
        </Space>
      )
    }
  ]

  return (
    <div>
      <div className="gp-page-head">
        <h1 className="gp-page-title">我的订单</h1>
        <p className="gp-page-sub">成团后凭核销码到自提点取货</p>
      </div>

      <Card className="gp-table-card">
        {isMobile ? (
          <div style={{ padding: '12px 0 4px' }}>
            {loading && <div className="gp-mempty">加载中…</div>}
            {!loading && rows.length === 0 && <div className="gp-mempty">还没有订单，去挑一场团购吧</div>}
            {rows.map((r) => {
              const meta = STATUS[r.status] ?? STATUS[0]
              const refund = r.refundStatus != null ? REFUND_STATUS[r.refundStatus] : null
              return (
                <div className="gp-mcard" key={r.id}>
                  <div className="gp-mcard-head">
                    <span className="gp-mcard-no">GP{String(r.orderNo ?? r.id).replace(/^GP/, '')}</span>
                    <Space size={4}>
                      <Tag color={meta.color} bordered={false}>{meta.text}</Tag>
                      {refund ? <Tag bordered={false} color={refund.color}>{refund.text}</Tag> : null}
                    </Space>
                  </div>
                  <div className="gp-mcard-body">
                    <div className="gp-mcard-title">{r.productName} × {r.quantity}</div>
                    <div className="gp-mcard-row">
                      <span>实付 <b className="gp-mcard-price">¥{r.amount}</b></span>
                      {(r.discountAmount ?? 0) > 0 && <span>已减 ¥{r.discountAmount}</span>}
                    </div>
                    <div className="gp-mcard-row">
                      <span>{fmtTime(r.createdAt)}</span>
                    </div>
                  </div>
                  <div className="gp-mcard-foot">
                    <Button size="small" onClick={() => show(r)}>详情</Button>
                    {r.status === 0 && (
                      <Button type="primary" size="small" onClick={() => pay(r)}>去支付</Button>
                    )}
                    {r.status === 0 && (
                      <Button size="small" danger onClick={() => cancel(r)}>取消</Button>
                    )}
                    {(r.status === 1 || r.status === 2) && (r.refundStatus === null || r.refundStatus === undefined) && (
                      <Button size="small" danger onClick={() => { setRefunding(r); setReason('') }}>
                        申请售后
                      </Button>
                    )}
                  </div>
                </div>
              )
            })}
            <div className="gp-mpager">
              <Pagination
                simple
                current={page.pageNum}
                pageSize={page.pageSize}
                total={total}
                onChange={(p, s) => setPage({ pageNum: p, pageSize: s })}
              />
            </div>
          </div>
        ) : (
          <Table<OrderVO>
            rowKey="id"
            loading={loading}
            columns={columns}
            dataSource={rows}
            scroll={{ x: 'max-content' }}
            pagination={{
              current: page.pageNum,
              pageSize: page.pageSize,
              total,
              showTotal: (t: number) => `共 ${t} 条`,
              onChange: (p, s) => setPage({ pageNum: p, pageSize: s })
            }}
          />
        )}
      </Card>

      <Modal
        open={!!refunding}
        title="申请售后"
        okText="提交申请"
        onOk={submitRefund}
        okButtonProps={{ loading: submitting }}
        onCancel={() => setRefunding(null)}
      >
        <p>订单号：{refunding?.orderNo}</p>
        <p>商品：{refunding?.productName} × {refunding?.quantity}</p>
        <p>可退金额：<b className="gp-amount">¥{refunding?.amount}</b></p>
        <p className="gp-section-desc">已核销订单不可退；提交后由管理员审核，通过后按实付金额退回。</p>
        <Input.TextArea
          rows={3}
          maxLength={200}
          placeholder="请说明申请原因，例如：临时出差无法自提"
          value={reason}
          onChange={(e) => setReason(e.target.value)}
        />
      </Modal>

      <Modal
        open={!!detail}
        footer={null}
        onCancel={() => setDetail(null)}
        title="订单详情"
      >
        {detail && (
          <Descriptions column={1} bordered size="small">
            <Descriptions.Item label="订单号">{detail.orderNo}</Descriptions.Item>
            <Descriptions.Item label="商品">{detail.productName}</Descriptions.Item>
            <Descriptions.Item label="数量">{detail.quantity}</Descriptions.Item>
            <Descriptions.Item label="商品金额">
              ¥{(detail.amount + (detail.discountAmount ?? 0)).toFixed(2)}
            </Descriptions.Item>
            {(detail.discountAmount ?? 0) > 0 && (
              <Descriptions.Item label="优惠抵扣">
                <span className="gp-amount">-¥{detail.discountAmount}</span>
              </Descriptions.Item>
            )}
            <Descriptions.Item label="实付金额">¥{detail.amount}</Descriptions.Item>
            <Descriptions.Item label="状态">
              <Tag color={STATUS[detail.status].color}>{STATUS[detail.status].text}</Tag>
            </Descriptions.Item>
            <Descriptions.Item label="核销码">
              {detail.verifyCode
                ? <b style={{ letterSpacing: 2, color: '#f04e23' }}>{detail.verifyCode}</b>
                : detail.status === 1
                  ? '拼团中，成团后生成'
                  : detail.status === 0
                    ? '待支付'
                    : detail.status === 6
                      ? '拼团失败，将自动退款'
                      : '-'}
            </Descriptions.Item>
            <Descriptions.Item label="自提点">{detail.pickupPointName ?? '-'}</Descriptions.Item>
            <Descriptions.Item label="支付时间">{detail.payTime ? fmtTime(detail.payTime) : '-'}</Descriptions.Item>
            <Descriptions.Item label="核销时间">{detail.verifyTime ? fmtTime(detail.verifyTime) : '-'}</Descriptions.Item>
          </Descriptions>
        )}
      </Modal>

      <PayModal
        open={payTarget !== null}
        order={payTarget}
        productName={payTarget?.name}
        onPaid={onPaid}
        onClose={() => {
          setPayTarget(null)
          message.info('订单已保留，可在「我的订单」里继续支付')
        }}
      />
    </div>
  )
}



