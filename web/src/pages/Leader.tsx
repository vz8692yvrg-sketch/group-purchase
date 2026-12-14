import { useEffect, useState } from 'react'
import { Card, Table, Button, Form, Input, InputNumber, Select, DatePicker, Tag, message, Modal, Tabs, Progress, Row, Col, Drawer, Space, Statistic, Popconfirm, Descriptions, Radio, Spin, Grid, Pagination } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import { CopyOutlined } from '@ant-design/icons'
import dayjs from 'dayjs'
import CoverImage, { coverUrlOf } from '../components/CoverImage'
import ImageUpload from '../components/ImageUpload'
import Countdown from '../components/Countdown'
import { get, post, put, patch } from '../api'
import { ACTIVITY_STATUS, ORDER_STATUS, fmtTime, statValueClass } from '../constants'
import type {
  CreateActivityForm, PageResult, ProductVO, ActivityVO, OrderVO, OrderManageQuery,
  SortingVO, SortingRowVO, CommissionVO, CommissionSummaryVO, PickupPointVO, PickupPointForm
} from '../types'

interface ActQuery {
  pageNum: number
  pageSize: number
  status?: number
}

/** 表格里的「商品」单元格：封面缩略图 + 名称；传了 onClick 就能像居民那样点开商品详情 */
export function ProductCell({ row, onClick }: { row: ActivityVO; onClick?: () => void }) {
  return (
    <div
      className={onClick ? 'gp-cell-product gp-cell-clickable' : 'gp-cell-product'}
      onClick={onClick}
      title={onClick ? '查看商品详情' : undefined}
    >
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
  const screens = Grid.useBreakpoint()
  // 手机上把表格换成卡片，避免列被切一半
  const isMobile = !screens.md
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

  // 商品详情：团长点「我的团购」里的商品图/名称就能看，和居民点商品图一个意思
  const [prodOpen, setProdOpen] = useState(false)
  const [prodDetail, setProdDetail] = useState<ProductVO | null>(null)
  const [prodLoading, setProdLoading] = useState(false)

  const openProduct = async (productId: number) => {
    setProdOpen(true)
    setProdDetail(null)
    setProdLoading(true)
    try {
      setProdDetail(await get<ProductVO>(`/products/${productId}`))
    } catch {
      message.error('商品信息加载失败')
      setProdOpen(false)
    } finally {
      setProdLoading(false)
    }
  }

  // 我的佣金：付款计提、核销结算、退款作废
  const [comm, setComm] = useState<CommissionSummaryVO | null>(null)
  const [commRows, setCommRows] = useState<CommissionVO[]>([])
  const [commTotal, setCommTotal] = useState(0)
  const [commPage, setCommPage] = useState(1)
  const [commStatus, setCommStatus] = useState<number | undefined>(undefined)
  const [commLoading, setCommLoading] = useState(false)
  const [form] = Form.useForm<CreateActivityForm>()

  // 我的自提点：名称 / 地址可维护，佣金比例与营业状态由管理员定义（只读）
  const [point, setPoint] = useState<PickupPointVO | null>(null)
  const [pointForm] = Form.useForm<PickupPointForm>()

  const loadPoint = async () => {
    const data = await get<PickupPointVO>('/leader/pickup-point')
    setPoint(data)
    pointForm.setFieldsValue({ name: data.name, address: data.address })
  }

  const loadMine = async () => {
    const data = await get<PageResult<ActivityVO>>('/activities', { pageNum: 1, pageSize: 100, scope: 'mine' })
    setMine(data.list ?? [])
  }

  useEffect(() => {
    get<ProductVO[]>('/products').then(setProducts)
    loadMine()
    loadPoint().catch(() => setPoint(null))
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
    let productId = values.productId
    let coverImg = values.coverImg || null
    // 团长自己上架的商品：先建商品，再拿返回的 id 开团
    if (values.source === 'new') {
      productId = await post<number>('/leader/products', {
        name: values.newName?.trim(),
        category: values.newCategory?.trim(),
        unit: values.newUnit || '份',
        originPrice: values.newOriginPrice,
        description: values.newDescription || null,
        coverImg: values.newCoverImg || null,
        status: 1
      })
      if (!coverImg) coverImg = values.newCoverImg || null
      get<ProductVO[]>('/products').then(setProducts)
    }
    await post<number>('/activities', {
      productId,
      coverImg,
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

  // 团长只能操作自己点位的活动：待开始可取消，进行中可提前终止（已支付订单逐笔退款）
  const endActivity = async (a: ActivityVO) => {
    await patch<null>(`/activities/${a.id}/status`, { status: 3 })
    message.success(a.status === 1 ? '活动已提前终止，已支付订单将逐笔退款' : '活动已取消')
    await loadMine()
    setActQuery({ ...actQuery })
  }

  const savePoint = async (values: PickupPointForm) => {
    await put<null>('/leader/pickup-point', values)
    message.success('自提点信息已更新')
    await loadPoint()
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
    {
      title: '商品', width: 230,
      render: (_: unknown, r: ActivityVO) => <ProductCell row={r} onClick={() => openProduct(r.productId)} />
    },
    {
      title: '团购价', width: 100,
      render: (_: unknown, r: ActivityVO) => <span className="gp-amount">¥{r.groupPrice}</span>
    },
    {
      title: '售卖进度', width: 170,
      render: (_: unknown, r: ActivityVO) => (
        <>
          <Progress percent={Math.min(100, Math.round(((r.sold ?? 0) / Math.max(r.stock, 1)) * 100))} showInfo={false} size="small" strokeColor={{ '0%': '#ffb25c', '100%': '#ff5f6d' }} />
          <span className="gp-section-desc">已售 {r.sold ?? 0} / 限量 {r.stock} 件</span>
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
      title: '操作', width: 290,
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
          {r.status === 0 && (
            <Popconfirm title="取消这场待开始的团购？" onConfirm={() => endActivity(r)}>
              <Button size="small" danger>取消</Button>
            </Popconfirm>
          )}
          {r.status === 1 && (
            <Popconfirm
              title="提前终止这场团购？"
              description="已支付订单将逐单自动退款，未支付订单关闭"
              onConfirm={() => endActivity(r)}
            >
              <Button size="small" danger>提前终止</Button>
            </Popconfirm>
          )}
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
  const finished = mine.filter((a) => a.status === 2).length
  const soldTotal = mine.reduce((s, a) => s + (a.sold ?? 0), 0)

  const stats = [
    { label: '我的团购', value: String(mine.length), extra: '我发起的活动场次', tone: 'stat-blue' },
    { label: '进行中', value: String(running), extra: '居民正在参团', tone: 'stat-orange' },
    { label: '已结束', value: String(finished), extra: '到点正常收团的场次', tone: 'stat-green' },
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
              <div className={statValueClass(s.value)}>{s.value}</div>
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
                  {isMobile ? (
                    <div>
                      {rows.map((r) => {
                        const meta = ACTIVITY_STATUS[r.status] ?? ACTIVITY_STATUS[0]
                        return (
                          <div className="gp-mcard" key={r.id}>
                            <div className="gp-mcard-head">
                              <span className="gp-mcard-no">{fmtTime(r.startTime)} 开团</span>
                              <Tag color={meta.color} bordered={false}>{meta.text}</Tag>
                            </div>
                            <div className="gp-mcard-body">
                              <div className="gp-mcard-title" onClick={() => openProduct(r.productId)}>{r.productName}</div>
                              <div className="gp-mcard-row">
                                <span>团购价 <b className="gp-mcard-price">¥{r.groupPrice}</b></span>
                                <span>已售 {r.sold ?? 0} / 限量 {r.stock} 件</span>
                              </div>
                              <Progress
                                percent={Math.min(100, Math.round(((r.sold ?? 0) / Math.max(r.stock, 1)) * 100))}
                                showInfo={false}
                                size="small"
                                strokeColor={{ '0%': '#ffb25c', '100%': '#ff5f6d' }}
                              />
                              <div className="gp-mcard-row">
                                {r.status === 1
                                  ? <Countdown target={r.endTime} prefix="距截止剩" />
                                  : <span>截止 {fmtTime(r.endTime)}</span>}
                              </div>
                            </div>
                            <div className="gp-mcard-foot">
                              <Button
                                size="small"
                                onClick={() => {
                                  setOrdQuery({ pageNum: 1, pageSize: 8, activityId: r.id })
                                  setTab('orders')
                                }}
                              >
                                参团居民
                              </Button>
                              <Button size="small" type="primary" ghost onClick={() => openSorting(r)}>分拣单</Button>
                              {r.status === 0 && (
                                <Popconfirm title="取消这场待开始的团购？" onConfirm={() => endActivity(r)}>
                                  <Button size="small" danger>取消</Button>
                                </Popconfirm>
                              )}
                              {r.status === 1 && (
                                <Popconfirm
                                  title="提前终止这场团购？"
                                  description="已支付订单将逐单自动退款，未支付订单关闭"
                                  onConfirm={() => endActivity(r)}
                                >
                                  <Button size="small" danger>提前终止</Button>
                                </Popconfirm>
                              )}
                            </div>
                          </div>
                        )
                      })}
                      <div className="gp-mpager">
                        <Pagination
                          simple
                          current={actQuery.pageNum}
                          pageSize={actQuery.pageSize}
                          total={actTotal}
                          onChange={(p, s) => setActQuery({ pageNum: p, pageSize: s, status: actQuery.status })}
                        />
                      </div>
                    </div>
                  ) : (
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
                  )}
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
                  {isMobile ? (
                    <div>
                      {orders.map((r) => {
                        const meta = ORDER_STATUS[r.status] ?? ORDER_STATUS[0]
                        return (
                          <div className="gp-mcard" key={r.id}>
                            <div className="gp-mcard-head">
                              <span className="gp-mcard-no">GP{String(r.orderNo ?? r.id).replace(/^GP/, '')}</span>
                              <Tag color={meta.color} bordered={false}>{meta.text}</Tag>
                            </div>
                            <div className="gp-mcard-body">
                              <div className="gp-mcard-title">{r.productName} × {r.quantity}</div>
                              <div className="gp-mcard-row">
                                <span>{r.userName || '居民'}</span>
                                <span>金额 <b className="gp-mcard-price">¥{r.amount}</b></span>
                              </div>
                              {r.verifyCode && (
                                <div className="gp-mcard-row">
                                  <span>核销码 <b className="gp-verify-code">{r.verifyCode}</b></span>
                                </div>
                              )}
                            </div>
                            <div className="gp-mcard-foot">
                              {r.status === 2 && (
                                <Button size="small" type="primary" onClick={() => setVerifying(r)}>核销</Button>
                              )}
                            </div>
                          </div>
                        )
                      })}
                      <div className="gp-mpager">
                        <Pagination
                          simple
                          current={ordQuery.pageNum}
                          pageSize={ordQuery.pageSize}
                          total={ordTotal}
                          onChange={(p, s) => setOrdQuery({ ...ordQuery, pageNum: p, pageSize: s })}
                        />
                      </div>
                    </div>
                  ) : (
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
                  )}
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
                  <Form.Item name="source" label="商品来源" initialValue="platform" extra="平台没有合适的商品时，可以在这里自己上架一个，建完直接开团">
                    <Radio.Group size="large" optionType="button" buttonStyle="solid">
                      <Radio.Button value="platform">选平台商品</Radio.Button>
                      <Radio.Button value="new">自己上架新商品</Radio.Button>
                    </Radio.Group>
                  </Form.Item>
                  <Form.Item noStyle shouldUpdate={(prev, cur) => prev.source !== cur.source}>
                    {({ getFieldValue }) =>
                      getFieldValue('source') === 'new' ? (
                        <>
                          <Form.Item
                            name="newName"
                            label="商品名称"
                            rules={[{ required: true, message: '请输入商品名称' }]}
                          >
                            <Input size="large" maxLength={64} placeholder="例如：本地现摘小青菜" />
                          </Form.Item>
                          <Row gutter={12}>
                            <Col span={12}>
                              <Form.Item
                                name="newCategory"
                                label="分类"
                                rules={[{ required: true, message: '请输入分类' }]}
                              >
                                <Input size="large" maxLength={32} placeholder="蔬菜 / 水果 / 肉禽" />
                              </Form.Item>
                            </Col>
                            <Col span={12}>
                              <Form.Item name="newUnit" label="计价单位" initialValue="份">
                                <Input size="large" maxLength={8} placeholder="斤 / 份 / 袋" />
                              </Form.Item>
                            </Col>
                          </Row>
                          <Form.Item
                            name="newOriginPrice"
                            label="商品原价（市场价）"
                            rules={[{ required: true, message: '请输入原价' }]}
                            extra="团购价要低于这个原价，居民下单时能看到原价划线和省了多少"
                          >
                            <InputNumber size="large" min={0.01} precision={2} style={{ width: '100%' }} addonBefore="¥" />
                          </Form.Item>
                          <Form.Item name="newCoverImg" label="商品封面" extra="选填。不上传就显示灰色占位图，也可以只传下面的活动封面">
                            <ImageUpload size={104} placeholder="上传封面" />
                          </Form.Item>
                          <Form.Item name="newDescription" label="商品描述">
                            <Input.TextArea rows={3} maxLength={255} showCount placeholder="产地、规格、保存方式等，选填" />
                          </Form.Item>
                          <div className="gp-buy-bar" style={{ marginTop: 0, marginBottom: 16 }}>
                            <b>自己上架说明</b>
                            <span className="gp-section-desc">
                              新商品提交后直接上架，马上用于这一场团购，以后开团也能在商品列表里选到；管理员在后台同样能看到并维护它。
                            </span>
                          </div>
                        </>
                      ) : (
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
                      )
                    }
                  </Form.Item>
                  <Form.Item
                    name="coverImg"
                    label="活动封面"
                    extra="选填。不上传时使用商品自带封面；建议正方形图片，展示在列表卡片顶部"
                  >
                    <ImageUpload size={104} placeholder="上传封面" />
                  </Form.Item>
                  <Form.Item
                    name="groupPrice"
                    label="团购价"
                    dependencies={['productId', 'source', 'newOriginPrice']}
                    extra="团购价必须低于所选商品（或自己上架商品）的原价"
                    rules={[
                      { required: true, message: '请输入团购价' },
                      ({ getFieldValue }) => ({
                        validator(_, value) {
                          if (value == null) return Promise.resolve()
                          const origin = getFieldValue('source') === 'new'
                            ? Number(getFieldValue('newOriginPrice') ?? 0)
                            : Number(products.find((x) => x.id === getFieldValue('productId'))?.originPrice ?? 0)
                          if (!origin) return Promise.resolve()
                          if (Number(value) >= origin) {
                            return Promise.reject(new Error(`团购价必须低于原价 ¥${origin}`))
                          }
                          return Promise.resolve()
                        }
                      })
                    ]}
                  >
                    <InputNumber size="large" min={0.01} precision={2} style={{ width: '100%' }} addonBefore="¥" />
                  </Form.Item>
                  <Form.Item
                    name="targetCount"
                    label="成团人数"
                    extra="凑够这个人数才算成团，成团后居民才能凭核销码提货；到点没凑够则全额退款"
                    rules={[{ required: true }]}
                  >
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
                    extra="单场团购最长 24 小时；倒计时内居民随时可参团，到点自动收团"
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
                      开团时间一到就进入「进行中」，截止前都能下单；库存抢完立刻停止接单。居民付款后先进入「拼团中」，
                      凑够成团人数才统一转「待提货」并发放核销码；到点没凑够，已付的钱全额退回。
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
                        <div className={statValueClass('¥' + (comm?.pendingAmount ?? 0))}>¥{comm?.pendingAmount ?? 0}</div>
                        <div className="gp-stat-extra">已付款未提货</div>
                      </div>
                    </Col>
                    <Col xs={12} md={6}>
                      <div className="gp-stat-card stat-green">
                        <div className="gp-stat-label">已结算</div>
                        <div className={statValueClass('¥' + (comm?.settledAmount ?? 0))}>¥{comm?.settledAmount ?? 0}</div>
                        <div className="gp-stat-extra">居民已提货</div>
                      </div>
                    </Col>
                    <Col xs={12} md={6}>
                      <div className="gp-stat-card stat-purple">
                        <div className="gp-stat-label">已作废</div>
                        <div className={statValueClass('¥' + (comm?.voidAmount ?? 0))}>¥{comm?.voidAmount ?? 0}</div>
                        <div className="gp-stat-extra">售后退款订单</div>
                      </div>
                    </Col>
                    <Col xs={12} md={6}>
                      <div className="gp-stat-card stat-blue">
                        <div className="gp-stat-label">佣金单数</div>
                        <div className={statValueClass(String(comm?.orderCount ?? 0))}>{comm?.orderCount ?? 0}</div>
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
                      付款成功即生成「待结算」，核销提货后转「已结算」；订单退款则不计佣。
                    </span>
                  </div>
                </>
              )
            },
            {
              key: 'point',
              label: '我的自提点',
              children: (
                <div style={{ maxWidth: 640, padding: '8px 0 12px' }}>
                  {point ? (
                    <>
                      <Descriptions
                        column={1}
                        size="small"
                        bordered
                        items={[
                          { key: 'status', label: '营业状态', children: point.status === 1 ? <Tag color="green">营业中</Tag> : <Tag color="red">已停用（管理员）</Tag> },
                          { key: 'rate', label: '佣金比例', children: `${(Number(point.commissionRate) * 100).toFixed(1)}%（由管理员设置）` }
                        ]}
                      />
                      <Form<PickupPointForm>
                        form={pointForm}
                        layout="vertical"
                        style={{ marginTop: 16 }}
                        onFinish={savePoint}
                      >
                        <Form.Item name="name" label="自提点名称" rules={[{ required: true, message: '请输入自提点名称' }, { max: 64 }]}>
                          <Input size="large" placeholder="例如：桂花苑自提点" />
                        </Form.Item>
                        <Form.Item name="address" label="详细地址" rules={[{ required: true, message: '请输入详细地址' }, { max: 255 }]}>
                          <Input size="large" placeholder="居民按这个地址来取货" />
                        </Form.Item>
                        <Button type="primary" htmlType="submit">保存自提点信息</Button>
                      </Form>
                      <p className="gp-section-desc" style={{ marginTop: 12 }}>
                        团长可维护名称与地址；佣金比例、营业状态由管理员统一管理，停用后不能开新团。
                      </p>
                    </>
                  ) : (
                    <p className="gp-section-desc">当前账号尚未绑定自提点，请联系平台管理员绑定后再开团。</p>
                  )}
                </div>
              )
            }
          ]}
        />
      </Card>

      <Drawer open={prodOpen} onClose={() => setProdOpen(false)} width={460} title="商品详情">
        {prodLoading || !prodDetail ? (
          <div style={{ padding: '60px 0', textAlign: 'center' }}>
            <Spin />
          </div>
        ) : (
          <>
            <div className="gp-detail-cover">
              <CoverImage
                src={prodDetail.coverImg || ''}
                alt={prodDetail.name}
                className="gp-admin-cover-img"
                fallback={<span className="gp-admin-cover-img gp-thumb-fallback">{prodDetail.name.slice(0, 1)}</span>}
              />
            </div>
            <h3 className="gp-detail-name">{prodDetail.name}</h3>
            <div className="gp-detail-tags">
              <Tag bordered={false}>{prodDetail.category || '未分类'}</Tag>
              {prodDetail.status === 1
                ? <Tag bordered={false} color="green">上架中</Tag>
                : <Tag bordered={false} color="default">已下架</Tag>}
            </div>
            <Descriptions
              column={1}
              size="small"
              style={{ marginTop: 14 }}
              items={[
                { key: 'price', label: '原价', children: <span className="gp-amount">¥{prodDetail.originPrice}</span> },
                { key: 'unit', label: '计价单位', children: prodDetail.unit || '份' },
                { key: 'id', label: '商品编号', children: `SP${String(prodDetail.id).padStart(4, '0')}` }
              ]}
            />
            <div className="gp-detail-block">
              <div className="gp-detail-block-title">商品描述</div>
              <p className="gp-detail-text">{prodDetail.description || '暂无描述'}</p>
            </div>
            <p className="gp-section-desc" style={{ marginTop: 16 }}>
              原价是给居民看的划线价，你开团时填的团购价必须低于它。
            </p>
          </>
        )}
      </Drawer>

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



