import { useEffect, useState } from 'react'
import { Card, Table, Button, Form, InputNumber, Select, DatePicker, Tag, message, Modal, Tabs, Progress, Row, Col, Drawer, Space, Statistic } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import { CopyOutlined } from '@ant-design/icons'
import dayjs from 'dayjs'
import CoverImage, { coverUrlOf } from '../components/CoverImage'
import ImageUpload from '../components/ImageUpload'
import Countdown from '../components/Countdown'
import { get, post } from '../api'
import { ACTIVITY_STATUS, ORDER_STATUS, fmtTime } from '../constants'
import type {
  CreateActivityForm, PageResult, ProductVO, ActivityVO, OrderVO, OrderManageQuery,
  SortingVO, SortingRowVO, CommissionVO, CommissionSummaryVO
} from '../types'

interface ActQuery {
  pageNum: number
  pageSize: number
  status?: number
}

/** 表格里的「商品」单元格：封面缩略图 + 名称 */
export function ProductCell({ row }: { row: ActivityVO }) {
  return (
    <div className="gp-cell-product">
      <CoverImage
        src={coverUrlOf(row)}
        alt={row.productName}
        className="gp-thumb"
        fallback={<span className="gp-thumb gp-thumb-empty" />}
      />
      <b>{row.productName}</b>
    </div>
  )
}

export default function Leader() {
  const [products, setProducts] = useState<ProductVO[]>([])
  // mine：当前团长的全部活动，用于顶部概览和「参团居民」的活动筛选项
  const [mine, setMine] = useState<ActivityVO[]>([])
  const [rows, setRows] = useState<ActivityVO[]>([])
  const [actTotal, setActTotal] = useState(0)
  const [actQuery, setActQuery] = useState<ActQuery>({ pageNum: 1, pageSize: 8 })
  const [actLoading, setActLoading] = useState(false)

  const [orders, setOrders] = useState<OrderVO[]>([])
  const [ordTotal, setOrdTotal] = useState(0)
  const [ordQuery, setOrdQuery] = useState<OrderManageQuery>({ pageNum: 1, pageSize: 8 })
  const [ordLoading, setOrdLoading] = useState(false)

  const [tab, setTab] = useState('mine')
  const [verifying, setVerifying] = useState<OrderVO | null>(null)
  // 分拣单：按活动聚合所有已支付订单，团长照着备货
  const [sortingOf, setSortingOf] = useState<ActivityVO | null>(null)
  const [sorting, setSorting] = useState<SortingVO | null>(null)
  const [sortingLoading, setSortingLoading] = useState(false)

  // 我的佣金：成团计提、核销结算、退款作废
  const [comm, setComm] = useState<CommissionSummaryVO | null>(null)
  const [commRows, setCommRows] = useState<CommissionVO[]>([])
  const [commTotal, setCommTotal] = useState(0)
  const [commPage, setCommPage] = useState(1)
  const [commStatus, setCommStatus] = useState<number | undefined>(undefined)
  const [commLoading, setCommLoading] = useState(false)
  const [form] = Form.useForm<CreateActivityForm>()

  const loadMine = async () => {
    const data = await get<PageResult<ActivityVO>>('/activities', { pageNum: 1, pageSize: 100, scope: 'mine' })
    setMine(data.list ?? [])
  }

  useEffect(() => {
    get<ProductVO[]>('/products').then(setProducts)
    loadMine()
  }, [])

  // 我的团购：只查当前团长发起的活动
  useEffect(() => {
    setActLoading(true)
    get<PageResult<ActivityVO>>('/activities', { ...actQuery, scope: 'mine' })
      .then((d) => {
        setRows(d.list ?? [])
        setActTotal(d.total ?? 0)
      })
      .finally(() => setActLoading(false))
  }, [actQuery])

  // 参团居民：本自提点下所有居民的订单
  useEffect(() => {
    setOrdLoading(true)
    get<PageResult<OrderVO>>('/leader/orders', { ...ordQuery })
      .then((d) => {
        setOrders(d.list ?? [])
        setOrdTotal(d.total ?? 0)
      })
      .finally(() => setOrdLoading(false))
  }, [ordQuery])

  const create = async (values: CreateActivityForm) => {
    // 限时开团：结束时间由「开团时间 + 限时时长」算出，不允许挂长期活动
    const start = values.startAt
    const end = start.add(values.hours, 'hour')
    await post<number>('/activities', {
      productId: values.productId,
      coverImg: values.coverImg || null,
      groupPrice: values.groupPrice,
      targetCount: values.targetCount,
      limitPerUser: values.limitPerUser,
      stock: values.stock,
      startTime: start.format('YYYY-MM-DDTHH:mm:ss'),
      endTime: end.format('YYYY-MM-DDTHH:mm:ss')
    })
    message.success('开团成功，活动已进入「我的团购」')
    form.resetFields()
    await loadMine()
    setActQuery({ pageNum: 1, pageSize: 8 })
    setTab('mine')
  }

  const doVerify = async () => {
    if (!verifying?.verifyCode) return
    await post<null>(`/orders/${verifying.id}/verify`, { verifyCode: verifying.verifyCode })
    message.success('核销成功')
    setVerifying(null)
    setOrdQuery({ ...ordQuery })
  }

  const loadCommission = (pageNum = 1, status: number | undefined = commStatus) => {
    setCommLoading(true)
    Promise.all([
      get<CommissionSummaryVO>('/leader/commissions/summary'),
      get<PageResult<CommissionVO>>('/leader/commissions', { pageNum, pageSize: 8, status })
    ])
      .then(([summary, page]) => {
        setComm(summary)
        setCommRows(page.list ?? [])
        setCommTotal(page.total ?? 0)
        setCommPage(pageNum)
      })
      .finally(() => setCommLoading(false))
  }

  const commColumns: ColumnsType<CommissionVO> = [
    { title: '订单号', width: 170, render: (_: unknown, r: CommissionVO) => <span className="gp-order-no">GP{String(r.orderId).padStart(8, '0')}</span> },
    { title: '商品', dataIndex: 'productName', width: 160 },
    {
      title: '订单实付', width: 110,
      render: (_: unknown, r: CommissionVO) => <span className="gp-amount">¥{r.orderAmount}</span>
    },
    {
      title: '计提比例', width: 100,
      render: (_: unknown, r: CommissionVO) => `${(Number(r.rate) * 100).toFixed(1)}%`
    },
    {
      title: '佣金', width: 110,
      render: (_: unknown, r: CommissionVO) => <b className="gp-amount">¥{r.amount}</b>
    },
    {
      title: '状态', width: 100,
      render: (_: unknown, r: CommissionVO) => {
        if (r.status === 1) return <Tag bordered={false} color="green">已结算</Tag>
        if (r.status === 2) return <Tag bordered={false} color="default">已作废</Tag>
        return <Tag bordered={false} color="gold">待结算</Tag>
      }
    },
    { title: '生成时间', width: 170, render: (_: unknown, r: CommissionVO) => fmtTime(r.createdAt) },
    { title: '结算时间', width: 170, render: (_: unknown, r: CommissionVO) => (r.settledAt ? fmtTime(r.settledAt) : '-') }
  ]

  const openSorting = (a: ActivityVO) => {
    setSortingOf(a)
    setSorting(null)
    setSortingLoading(true)
    get<SortingVO>(`/leader/activities/${a.id}/sorting`)
      .then(setSorting)
      .catch(() => setSorting(null))
      .finally(() => setSortingLoading(false))
  }

  const sortingColumns: ColumnsType<SortingRowVO> = [
    { title: '订单号', dataIndex: 'orderNo', width: 170, render: (v: string) => <span className="gp-order-no">{v}</span> },
    { title: '居民', dataIndex: 'userName', width: 100, render: (v?: string) => v || '居民' },
    { title: '数量', dataIndex: 'quantity', width: 80, render: (v: number) => <b>{v} 件</b> },
    { title: '核销码', dataIndex: 'verifyCode', width: 140, render: (v: string) => <b className="gp-verify-code">{v}</b> },
    {
      title: '提货状态', width: 110,
      render: (_: unknown, r: SortingRowVO) =>
        r.status === 3
          ? <Tag bordered={false} color="default">已核销</Tag>
          : <Tag bordered={false} color="orange">待提货</Tag>
    }
  ]

  const actColumns: ColumnsType<ActivityVO> = [
    { title: '商品', width: 230, render: (_: unknown, r: ActivityVO) => <ProductCell row={r} /> },
    {
      title: '团购价', width: 100,
      render: (_: unknown, r: ActivityVO) => <span className="gp-amount">¥{r.groupPrice}</span>
    },
    {
      title: '参团进度', width: 170,
      render: (_: unknown, r: ActivityVO) => (
        <>
          <Progress percent={Math.min(100, Math.round((r.sold / Math.max(r.targetCount, 1)) * 100))} showInfo={false} size="small" strokeColor={{ '0%': '#ffb25c', '100%': '#ff5f6d' }} />
          <span className="gp-section-desc">已售 {r.sold} 件 / {r.targetCount} 人成团</span>
        </>
      )
    },
    {
      title: '库存', width: 110,
      render: (_: unknown, r: ActivityVO) => `${r.sold} / ${r.stock}`
    },
    {
      title: '状态', width: 100,
      render: (_: unknown, r: ActivityVO) => {
        const meta = ACTIVITY_STATUS[r.status] ?? ACTIVITY_STATUS[0]
        return <Tag bordered={false} color={meta.color}>{meta.text}</Tag>
      }
    },
    { title: '结束时间', width: 170, render: (_: unknown, r: ActivityVO) => fmtTime(r.endTime) },
    {
      title: '限时状态', width: 150,
      render: (_: unknown, r: ActivityVO) =>
        r.status === 1
          ? <Countdown target={r.endTime} prefix="剩" />
          : <span className="gp-section-desc">{r.status === 0 ? '未开始' : '已截止'}</span>
    },
    {
      title: '操作', width: 200,
      render: (_: unknown, r: ActivityVO) => (
        <Space size={4}>
          <Button
            size="small"
            onClick={() => {
              setOrdQuery({ pageNum: 1, pageSize: 8, activityId: r.id })
              setTab('orders')
            }}
          >
            参团居民
          </Button>
          <Button size="small" type="primary" ghost onClick={() => openSorting(r)}>
            分拣单
          </Button>
        </Space>
      )
    }
  ]

  const ordColumns: ColumnsType<OrderVO> = [
    { title: '订单号', dataIndex: 'orderNo', width: 170, render: (v: string) => <span className="gp-order-no">{v}</span> },
    { title: '居民', dataIndex: 'userName', width: 100, render: (v?: string) => v || '居民' },
    { title: '商品', dataIndex: 'productName', width: 170 },
    { title: '数量', dataIndex: 'quantity', width: 70 },
    { title: '金额', dataIndex: 'amount', width: 100, render: (v: number) => <span className="gp-amount">¥{v}</span> },
    {
      title: '状态', width: 100,
      render: (_: unknown, r: OrderVO) => {
        const meta = ORDER_STATUS[r.status] ?? ORDER_STATUS[0]
        return <Tag bordered={false} color={meta.color}>{meta.text}</Tag>
      }
    },
    {
      title: '核销码', dataIndex: 'verifyCode', width: 140,
      render: (v?: string) => (v ? <b className="gp-verify-code">{v}</b> : '-')
    },
    { title: '下单时间', width: 160, render: (_: unknown, r: OrderVO) => fmtTime(r.createdAt) },
    {
      title: '操作', width: 100,
      render: (_: unknown, r: OrderVO) =>
        r.status === 2 && r.verifyCode ? (
          <Button type="primary" size="small" onClick={() => setVerifying(r)}>核销</Button>
        ) : null
    }
  ]

  const running = mine.filter((a) => a.status === 1).length
  const success = mine.filter((a) => a.status === 2).length
  const soldTotal = mine.reduce((s, a) => s + (a.sold ?? 0), 0)

  const stats = [
    { label: '我的团购', value: String(mine.length), extra: '我发起的活动场次', tone: 'stat-blue' },
    { label: '进行中', value: String(running), extra: '居民正在参团', tone: 'stat-orange' },
    { label: '已成团', value: String(success), extra: '拼团成功的场次', tone: 'stat-green' },
    { label: '累计售出', value: String(soldTotal), extra: '我发起活动的售出件数', tone: 'stat-purple' }
  ]

  return (
    <div>
      <div className="gp-page-head">
        <h1 className="gp-page-title">团长工作台</h1>
        <p className="gp-page-sub">管理我发起的团购和本自提点居民的参团订单，也可发起新的团购</p>
      </div>

      <Row gutter={[16, 16]}>
        {stats.map((s) => (
          <Col xs={12} md={6} key={s.label}>
            <div className={`gp-stat-card ${s.tone}`}>
              <div className="gp-stat-label">{s.label}</div>
              <div className="gp-stat-value">{s.value}</div>
              <div className="gp-stat-extra">{s.extra}</div>
            </div>
          </Col>
        ))}
      </Row>

      <Card className="gp-tabs-card" style={{ marginTop: 20 }} styles={{ body: { paddingTop: 4 } }}>
        <Tabs
          activeKey={tab}
          onChange={(k) => {
            setTab(k)
            if (k === 'commission') loadCommission(1)
          }}
          items={[
            {
              key: 'mine',
              label: '我的团购',
              children: (
                <>
                  <div className="gp-table-toolbar">
                    <span className="gp-section-desc">按状态筛选</span>
                    <Select<number>
                      allowClear
                      placeholder="全部状态"
                      style={{ width: 140 }}
                      options={Object.entries(ACTIVITY_STATUS).map(([k, v]) => ({ value: Number(k), label: v.text }))}
                      value={actQuery.status}
                      onChange={(v) => setActQuery({ pageNum: 1, pageSize: 8, status: v })}
                    />
                    <span className="gp-section-desc">共 {actTotal} 场</span>
                  </div>
                  <Table<ActivityVO>
                    rowKey="id"
                    loading={actLoading}
                    columns={actColumns}
                    dataSource={rows}
                    scroll={{ x: 980 }}
                    pagination={{
                      current: actQuery.pageNum, pageSize: actQuery.pageSize, total: actTotal,
                      showTotal: (t: number) => `共 ${t} 条`,
                      onChange: (p, s) => setActQuery({ pageNum: p, pageSize: s, status: actQuery.status })
                    }}
                  />
                </>
              )
            },
            {
              key: 'orders',
              label: '参团居民',
              children: (
                <>
                  <div className="gp-table-toolbar">
                    <span className="gp-section-desc">团购活动</span>
                    <Select<number>
                      allowClear
                      placeholder="全部活动"
                      style={{ width: 220 }}
                      value={ordQuery.activityId}
                      options={mine.map((a) => ({ value: a.id, label: a.productName }))}
                      onChange={(v) => setOrdQuery({ pageNum: 1, pageSize: 8, activityId: v })}
                    />
                    <span className="gp-section-desc">订单状态</span>
                    <Select<number>
                      allowClear
                      placeholder="全部状态"
                      style={{ width: 140 }}
                      value={ordQuery.status}
                      options={Object.entries(ORDER_STATUS).map(([k, v]) => ({ value: Number(k), label: v.text }))}
                      onChange={(v) => setOrdQuery({ pageNum: 1, pageSize: 8, activityId: ordQuery.activityId, status: v })}
                    />
                    <span className="gp-section-desc">共 {ordTotal} 单</span>
                  </div>
                  <Table<OrderVO>
                    rowKey="id"
                    loading={ordLoading}
                    columns={ordColumns}
                    dataSource={orders}
                    scroll={{ x: 1020 }}
                    pagination={{
                      current: ordQuery.pageNum, pageSize: ordQuery.pageSize, total: ordTotal,
                      showTotal: (t: number) => `共 ${t} 条`,
                      onChange: (p, s) => setOrdQuery({ ...ordQuery, pageNum: p, pageSize: s })
                    }}
                  />
                </>
              )
            },
            {
              key: 'create',
              label: '发起团购',
              children: (
                <Form<CreateActivityForm>
                  form={form}
                  layout="vertical"
                  style={{ maxWidth: 560, padding: '8px 0 12px' }}
                  onFinish={create}
                  initialValues={{
                    targetCount: 5,
                    limitPerUser: 2,
                    stock: 100,
                    hours: 24,
                    startAt: dayjs()
                  }}
                >
                  <Form.Item name="productId" label="商品" rules={[{ required: true, message: '请选择商品' }]}>
                    <Select<number>
                      size="large"
                      showSearch
                      placeholder="选择要开团的商品"
                      optionFilterProp="label"
                      options={products.map((p) => ({
                        value: p.id,
                        label: p.name + '（原价 ¥' + p.originPrice + '）'
                      }))}
                    />
                  </Form.Item>
                  <Form.Item
                    name="coverImg"
                    label="活动封面"
                    extra="选填。不上传时使用商品自带封面；建议正方形图片，展示在列表卡片顶部"
                  >
                    <ImageUpload size={104} placeholder="上传封面" />
                  </Form.Item>
                  <Form.Item name="groupPrice" label="团购价" rules={[{ required: true, message: '请输入团购价' }]}>
                    <InputNumber size="large" min={0.01} precision={2} style={{ width: '100%' }} addonBefore="¥" />
                  </Form.Item>
                  <Form.Item name="targetCount" label="成团人数" rules={[{ required: true }]}>
                    <InputNumber size="large" min={2} max={100} style={{ width: '100%' }} />
                  </Form.Item>
                  <Form.Item name="limitPerUser" label="每人限购" rules={[{ required: true }]}>
                    <InputNumber size="large" min={1} max={10} style={{ width: '100%' }} />
                  </Form.Item>
                  <Form.Item name="stock" label="库存" rules={[{ required: true }]}>
                    <InputNumber size="large" min={1} style={{ width: '100%' }} />
                  </Form.Item>
                  <Form.Item name="startAt" label="开团时间" rules={[{ required: true, message: '请选择开团时间' }]}>
                    <DatePicker showTime size="large" style={{ width: '100%' }} placeholder="选择开团时间" />
                  </Form.Item>
                  <Form.Item
                    name="hours"
                    label="限时时长"
                    rules={[{ required: true, message: '请选择限时时长' }]}
                    extra="单场团购最长 24 小时；到点未成团自动置为失败并退款"
                  >
                    <Select<number>
                      size="large"
                      options={[
                        { value: 1, label: '限时 1 小时（秒杀冲刺）' },
                        { value: 3, label: '限时 3 小时' },
                        { value: 6, label: '限时 6 小时' },
                        { value: 12, label: '限时 12 小时' },
                        { value: 24, label: '限时 24 小时（当日达）' }
                      ]}
                    />
                  </Form.Item>
                  <div className="gp-buy-bar" style={{ marginTop: 4 }}>
                    <b>限时开团说明</b>
                    <span className="gp-section-desc">
                      活动创建后为「待开始」，到开团时间自动转为「进行中」；倒计时结束仍未满团则自动失败并退款。
                    </span>
                  </div>
                  <Button type="primary" size="large" htmlType="submit" style={{ marginTop: 16 }}>
                    提交开团
                  </Button>
                </Form>
              )
            },
            {
              key: 'commission',
              label: '我的佣金',
              children: (
                <>
                  <Row gutter={[12, 12]} style={{ margin: '4px 0 14px' }}>
                    <Col xs={12} md={6}>
                      <div className="gp-stat-card stat-orange">
                        <div className="gp-stat-label">待结算</div>
                        <div className="gp-stat-value">¥{comm?.pendingAmount ?? 0}</div>
                        <div className="gp-stat-extra">成团未提货</div>
                      </div>
                    </Col>
                    <Col xs={12} md={6}>
                      <div className="gp-stat-card stat-green">
                        <div className="gp-stat-label">已结算</div>
                        <div className="gp-stat-value">¥{comm?.settledAmount ?? 0}</div>
                        <div className="gp-stat-extra">居民已提货</div>
                      </div>
                    </Col>
                    <Col xs={12} md={6}>
                      <div className="gp-stat-card stat-purple">
                        <div className="gp-stat-label">已作废</div>
                        <div className="gp-stat-value">¥{comm?.voidAmount ?? 0}</div>
                        <div className="gp-stat-extra">售后退款订单</div>
                      </div>
                    </Col>
                    <Col xs={12} md={6}>
                      <div className="gp-stat-card stat-blue">
                        <div className="gp-stat-label">佣金单数</div>
                        <div className="gp-stat-value">{comm?.orderCount ?? 0}</div>
                        <div className="gp-stat-extra">累计计入的订单</div>
                      </div>
                    </Col>
                  </Row>

                  <div className="gp-table-toolbar">
                    <span className="gp-section-desc">按状态筛选</span>
                    <Select<number>
                      allowClear
                      placeholder="全部状态"
                      style={{ width: 140 }}
                      value={commStatus}
                      options={[
                        { value: 0, label: '待结算' },
                        { value: 1, label: '已结算' },
                        { value: 2, label: '已作废' }
                      ]}
                      onChange={(v) => {
                        setCommStatus(v)
                        loadCommission(1, v)
                      }}
                    />
                    <span className="gp-section-desc">共 {commTotal} 单</span>
                  </div>

                  <Table<CommissionVO>
                    rowKey="id"
                    loading={commLoading}
                    columns={commColumns}
                    dataSource={commRows}
                    scroll={{ x: 980 }}
                    pagination={{
                      current: commPage, pageSize: 8, total: commTotal,
                      showTotal: (t: number) => `共 ${t} 条`,
                      onChange: (p) => loadCommission(p)
                    }}
                  />

                  <div className="gp-buy-bar" style={{ marginTop: 8 }}>
                    <b>佣金规则</b>
                    <span className="gp-section-desc">
                      按自提点设定的比例（默认 5%，即 pickup_point.commission_rate）对订单实付金额计提；
                      成团时生成「待结算」，居民核销提货后转「已结算」，售后退款则整单作废。
                    </span>
                  </div>
                </>
              )
            }
          ]}
        />
      </Card>

      <Modal
        open={!!verifying}
        title="核销提货"
        okText="确认核销"
        onOk={doVerify}
        onCancel={() => setVerifying(null)}
      >
        <p>订单号：{verifying?.orderNo}</p>
        <p>居民：{verifying?.userName || '居民'}</p>
        <p>商品：{verifying?.productName} × {verifying?.quantity}</p>
        <p>核销码：<b className="gp-verify-code">{verifying?.verifyCode}</b></p>
      </Modal>

      <Drawer
        open={!!sortingOf}
        onClose={() => setSortingOf(null)}
        width={760}
        title={'分拣单 · ' + (sorting?.productName ?? sortingOf?.productName ?? '')}
        extra={
          <Button
            icon={<CopyOutlined />}
            disabled={!sorting}
            onClick={() => {
              if (!sorting) return
              const head = [
                sorting.productName + ' 分拣单',
                '自提点：' + sorting.pickupPointName,
                '合计 ' + sorting.totalQuantity + ' 件 / ' + sorting.orderCount + ' 单',
                ''
              ]
              const body = sorting.rows.map(
                (r) => `${r.userName || '居民'}\t${r.quantity} 件\t${r.verifyCode}\t${r.phone || ''}`
              )
              navigator.clipboard.writeText([...head, ...body].join('\n'))
              message.success('分拣清单已复制，可直接粘到微信或打印')
            }}
          >
            复制清单
          </Button>
        }
      >
        <Row gutter={16} style={{ marginBottom: 16 }}>
          <Col span={8}><Statistic title="合计件数" value={sorting?.totalQuantity ?? 0} suffix="件" /></Col>
          <Col span={8}><Statistic title="待提货" value={sorting?.pendingCount ?? 0} suffix="单" /></Col>
          <Col span={8}><Statistic title="已核销" value={sorting?.verifiedCount ?? 0} suffix="单" /></Col>
        </Row>
        <Table<SortingRowVO>
          rowKey="orderId"
          size="small"
          loading={sortingLoading}
          columns={sortingColumns}
          dataSource={sorting?.rows ?? []}
          pagination={false}
          scroll={{ y: 420 }}
        />
        <p className="gp-section-desc" style={{ marginTop: 12 }}>
          只统计已支付（待提货 / 已核销）的订单；未支付和退款中的订单不进分拣单。
        </p>
      </Drawer>
    </div>
  )
}



