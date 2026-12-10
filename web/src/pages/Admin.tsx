import { useEffect, useState } from 'react'
import {
  Card, Row, Col, Table, Button, message, Tabs, Input, Select, Tag,
  Modal, Form, InputNumber, Switch, Popconfirm, Space, AutoComplete,
  DatePicker, Radio
} from 'antd'
import type { ColumnsType } from 'antd/es/table'
import {
  DownloadOutlined, TrophyOutlined, SearchOutlined,
  PlusOutlined, EditOutlined, DeleteOutlined, SoundOutlined, AppstoreOutlined,
  GiftOutlined, CustomerServiceOutlined
} from '@ant-design/icons'
import { get, http, post, put, patch, del } from '../api'
import { ACTIVITY_STATUS, ORDER_STATUS, fmtTime } from '../constants'
import { ProductCell } from './Leader'
import CoverImage from '../components/CoverImage'
import dayjs from 'dayjs'
import type { Dayjs } from 'dayjs'
import type {
  ActivityQuery, ActivityVO, CategoryVO, CouponForm, CouponVO, LeaderRankVO, NoticeForm, NoticeVO,
  OrderManageQuery, OrderVO, PageResult, ProductForm, ProductQuery, ProductVO, RefundApplyVO,
  StatsOverviewVO
} from '../types'

interface StatItem {
  label: string
  value: string
  extra: string
  tone: string
}

export default function Admin() {
  const [tab, setTab] = useState('board')

  // 运营看板
  const [ov, setOv] = useState<Partial<StatsOverviewVO>>({})
  const [leaders, setLeaders] = useState<LeaderRankVO[]>([])
  const [loading, setLoading] = useState(false)

  // 团购管理：全平台活动
  const [acts, setActs] = useState<ActivityVO[]>([])
  const [actTotal, setActTotal] = useState(0)
  const [actQuery, setActQuery] = useState<ActivityQuery>({ pageNum: 1, pageSize: 10, keyword: '' })
  const [actLoading, setActLoading] = useState(false)
  const [keyword, setKeyword] = useState('')

  // 订单管理：全平台订单
  const [orders, setOrders] = useState<OrderVO[]>([])
  const [ordTotal, setOrdTotal] = useState(0)
  const [ordQuery, setOrdQuery] = useState<OrderManageQuery>({ pageNum: 1, pageSize: 10 })
  const [ordLoading, setOrdLoading] = useState(false)

  const loadBoard = async () => {
    setLoading(true)
    try {
      const [a, b] = await Promise.all([
        get<StatsOverviewVO>('/admin/stats/overview'),
        get<LeaderRankVO[]>('/admin/stats/leaders', { limit: 10 })
      ])
      setOv(a)
      setLeaders(b)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadBoard()
  }, [])

  useEffect(() => {
    setActLoading(true)
    get<PageResult<ActivityVO>>('/activities', { ...actQuery })
      .then((d) => {
        setActs(d.list ?? [])
        setActTotal(d.total ?? 0)
      })
      .finally(() => setActLoading(false))
  }, [actQuery])

  useEffect(() => {
    setOrdLoading(true)
    get<PageResult<OrderVO>>('/admin/stats/orders', { ...ordQuery })
      .then((d) => {
        setOrders(d.list ?? [])
        setOrdTotal(d.total ?? 0)
      })
      .finally(() => setOrdLoading(false))
  }, [ordQuery])

  const exportExcel = async () => {
    try {
      const res = await http.get('/admin/stats/export', { responseType: 'blob' })
      const url = URL.createObjectURL(new Blob([res.data as BlobPart]))
      const a = document.createElement('a')
      a.href = url
      a.download = '团购订单明细.xlsx'
      a.click()
      URL.revokeObjectURL(url)
      message.success('导出成功')
    } catch {
      message.error('导出失败')
    }
  }

  const stats: StatItem[] = [
    { label: '活动总数', value: String(ov.activityTotal ?? 0), extra: '累计开团场次', tone: 'stat-blue' },
    { label: '已成团', value: String(ov.successCount ?? 0), extra: '拼团成功场次', tone: 'stat-green' },
    { label: 'GMV', value: '¥' + Number(ov.gmv ?? 0).toFixed(2), extra: '累计成交金额', tone: 'stat-orange' },
    { label: '退款金额', value: '¥' + Number(ov.refundAmount ?? 0).toFixed(2), extra: '未成团自动退款', tone: 'stat-amber' },
    { label: '失败活动', value: String(ov.failCount ?? 0), extra: '超时未成团', tone: 'stat-pink' },
    { label: '支付订单', value: String(ov.paidOrders ?? 0), extra: '已支付订单数', tone: 'stat-purple' }
  ]

  const rankColumns: ColumnsType<LeaderRankVO> = [
    {
      title: '排名', width: 80,
      render: (_: unknown, __: LeaderRankVO, i: number) => (
        <span style={{ fontWeight: 700, color: i < 3 ? '#f59e0b' : '#6b7a8c' }}>
          {i < 3 ? <TrophyOutlined style={{ marginRight: 4 }} /> : null}{i + 1}
        </span>
      )
    },
    { title: '团长', dataIndex: 'leaderName', width: 120 },
    { title: '自提点', dataIndex: 'pointName', width: 200 },
    { title: '成团场次', dataIndex: 'activityCount', width: 110 },
    { title: '成交订单', dataIndex: 'orderCount', width: 110 },
    {
      title: '成交额', dataIndex: 'gmv', width: 130,
      render: (v: number) => <span className="gp-amount">¥{v}</span>
    },
    {
      title: '核销率', dataIndex: 'verifyRate', width: 110,
      render: (v: number) => (v ?? 0) + '%'
    }
  ]

  // 团购管理：全平台每一场团购由哪位团长发起、卖得如何
  const actColumns: ColumnsType<ActivityVO> = [
    { title: '商品', width: 230, render: (_: unknown, r: ActivityVO) => <ProductCell row={r} /> },
    { title: '发起团长', dataIndex: 'leaderName', width: 110, render: (v?: string) => v || '-' },
    { title: '自提点', dataIndex: 'pickupPointName', width: 150 },
    {
      title: '团购价', width: 100,
      render: (_: unknown, r: ActivityVO) => <span className="gp-amount">¥{r.groupPrice}</span>
    },
    {
      title: '销量', width: 110,
      render: (_: unknown, r: ActivityVO) => `${r.sold} / ${r.stock}`
    },
    {
      title: '状态', width: 100,
      render: (_: unknown, r: ActivityVO) => {
        const meta = ACTIVITY_STATUS[r.status] ?? ACTIVITY_STATUS[0]
        return <Tag bordered={false} color={meta.color}>{meta.text}</Tag>
      }
    },
    { title: '开始时间', width: 160, render: (_: unknown, r: ActivityVO) => fmtTime(r.startTime) },
    { title: '结束时间', width: 160, render: (_: unknown, r: ActivityVO) => fmtTime(r.endTime) }
  ]

  // 订单管理：全平台订单，能看到下单居民和负责的团长
  const ordColumns: ColumnsType<OrderVO> = [
    { title: '订单号', dataIndex: 'orderNo', width: 170, render: (v: string) => <span className="gp-order-no">{v}</span> },
    { title: '居民', dataIndex: 'userName', width: 100, render: (v?: string) => v || '居民' },
    { title: '商品', dataIndex: 'productName', width: 160 },
    { title: '团长', dataIndex: 'leaderName', width: 100, render: (v?: string) => v || '-' },
    { title: '自提点', dataIndex: 'pickupPointName', width: 140 },
    { title: '数量', dataIndex: 'quantity', width: 70 },
    { title: '金额', dataIndex: 'amount', width: 100, render: (v: number) => <span className="gp-amount">¥{v}</span> },
    {
      title: '状态', width: 100,
      render: (_: unknown, r: OrderVO) => {
        const meta = ORDER_STATUS[r.status] ?? ORDER_STATUS[0]
        return <Tag bordered={false} color={meta.color}>{meta.text}</Tag>
      }
    },
    { title: '下单时间', width: 160, render: (_: unknown, r: OrderVO) => fmtTime(r.createdAt) }
  ]

  const board = (
    <>
      <Row gutter={[16, 16]}>
        {stats.map((s) => (
          <Col xs={12} md={8} lg={8} xl={4} key={s.label}>
            <div className={`gp-stat-card ${s.tone}`}>
              <div className="gp-stat-label">{s.label}</div>
              <div className="gp-stat-value">{s.value}</div>
              <div className="gp-stat-extra">{s.extra}</div>
            </div>
          </Col>
        ))}
      </Row>

      <Card className="gp-table-card" style={{ marginTop: 20 }} title="团长业绩排行 TOP10" loading={loading}>
        <Table<LeaderRankVO>
          rowKey="leaderId"
          columns={rankColumns}
          dataSource={leaders}
          pagination={false}
          scroll={{ x: 820 }}
        />
      </Card>
    </>
  )

  const activityTab = (
    <>
      <div className="gp-table-toolbar">
        <Input
          allowClear
          prefix={<SearchOutlined style={{ color: '#9aa7b5' }} />}
          placeholder="搜索商品或自提点"
          style={{ width: 240 }}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          onPressEnter={() => setActQuery({ pageNum: 1, pageSize: 10, keyword })}
        />
        <Select<number>
          allowClear
          placeholder="全部状态"
          style={{ width: 140 }}
          value={actQuery.status}
          options={Object.entries(ACTIVITY_STATUS).map(([k, v]) => ({ value: Number(k), label: v.text }))}
          onChange={(v) => setActQuery({ ...actQuery, pageNum: 1, status: v })}
        />
        <Button onClick={() => { setKeyword(''); setActQuery({ pageNum: 1, pageSize: 10, keyword: '' }) }}>重置</Button>
        <span className="gp-section-desc">全平台共 {actTotal} 场团购</span>
      </div>
      <Table<ActivityVO>
        rowKey="id"
        loading={actLoading}
        columns={actColumns}
        dataSource={acts}
        scroll={{ x: 1120 }}
        pagination={{
          current: actQuery.pageNum, pageSize: actQuery.pageSize, total: actTotal,
          showTotal: (t: number) => `共 ${t} 条`,
          onChange: (p, s) => setActQuery({ ...actQuery, pageNum: p, pageSize: s })
        }}
      />
    </>
  )

  const orderTab = (
    <>
      <div className="gp-table-toolbar">
        <span className="gp-section-desc">订单状态</span>
        <Select<number>
          allowClear
          placeholder="全部状态"
          style={{ width: 140 }}
          value={ordQuery.status}
          options={Object.entries(ORDER_STATUS).map(([k, v]) => ({ value: Number(k), label: v.text }))}
          onChange={(v) => setOrdQuery({ pageNum: 1, pageSize: 10, status: v })}
        />
        <Input
          allowClear
          prefix={<SearchOutlined style={{ color: '#9aa7b5' }} />}
          placeholder="搜索商品"
          style={{ width: 220 }}
          defaultValue={ordQuery.keyword}
          onPressEnter={(e) => setOrdQuery({ pageNum: 1, pageSize: 10, keyword: (e.target as HTMLInputElement).value || undefined })}
        />
        <span className="gp-section-desc">全平台共 {ordTotal} 笔订单</span>
      </div>
      <Table<OrderVO>
        rowKey="id"
        loading={ordLoading}
        columns={ordColumns}
        dataSource={orders}
        scroll={{ x: 1100 }}
        pagination={{
          current: ordQuery.pageNum, pageSize: ordQuery.pageSize, total: ordTotal,
          showTotal: (t: number) => `共 ${t} 条`,
          onChange: (p, s) => setOrdQuery({ ...ordQuery, pageNum: p, pageSize: s })
        }}
      />
    </>
  )

  return (
    <div>
      <div className="gp-page-head" style={{ display: 'flex', alignItems: 'flex-end', justifyContent: 'space-between', flexWrap: 'wrap', gap: 12 }}>
        <div>
          <h1 className="gp-page-title">后台管理</h1>
          <p className="gp-page-sub">管理全平台的团购活动与订单，并查看成交、退款和团长业绩</p>
        </div>
        <Button type="primary" size="large" icon={<DownloadOutlined />} loading={loading} onClick={exportExcel}>
          导出订单 Excel
        </Button>
      </div>

      <Card className="gp-tabs-card" styles={{ body: { paddingTop: 4 } }}>
        <Tabs
          activeKey={tab}
          onChange={setTab}
          items={[
            { key: 'board', label: '运营看板', children: board },
            { key: 'activities', label: '团购管理', children: activityTab },
            { key: 'orders', label: '订单管理', children: orderTab },
            { key: 'products', label: <span><AppstoreOutlined /> 商品管理</span>, children: <ProductManage /> },
            { key: 'notices', label: <span><SoundOutlined /> 公告管理</span>, children: <NoticeManage /> },
      { key: 'coupons', label: <span><GiftOutlined /> 优惠券</span>, children: <CouponManage /> },
      { key: 'refunds', label: <span><CustomerServiceOutlined /> 售后审核</span>, children: <RefundManage /> }
          ]}
        />
      </Card>
    </div>
  )
}

// ---------------------------------------------------------------------------
// 商品管理：后台新增 / 编辑 / 上下架 / 删除（被团购引用的只能下架）
// ---------------------------------------------------------------------------
function ProductManage() {
  const [rows, setRows] = useState<ProductVO[]>([])
  const [total, setTotal] = useState(0)
  const [query, setQuery] = useState<ProductQuery>({ pageNum: 1, pageSize: 10 })
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [open, setOpen] = useState(false)
  const [editing, setEditing] = useState<ProductVO | null>(null)
  const [categories, setCategories] = useState<CategoryVO[]>([])
  const [form] = Form.useForm<ProductForm>()

  const load = () => {
    setLoading(true)
    get<PageResult<ProductVO>>('/admin/products', { ...query })
      .then((d) => {
        setRows(d.list ?? [])
        setTotal(d.total ?? 0)
      })
      .finally(() => setLoading(false))
  }

  useEffect(load, [query])
  useEffect(() => {
    get<CategoryVO[]>('/products/categories').then(setCategories).catch(() => setCategories([]))
  }, [])

  const openCreate = () => {
    setEditing(null)
    setOpen(true)
  }

  const openEdit = (row: ProductVO) => {
    setEditing(row)
    setOpen(true)
  }

  // Modal 里的 Form 首次渲染才挂载，必须等 open 之后再回填，否则打开是空表单
  useEffect(() => {
    if (!open) return
    if (editing) {
      form.setFieldsValue({
        name: editing.name,
        coverImg: editing.coverImg,
        originPrice: editing.originPrice,
        category: editing.category,
        description: editing.description,
        unit: editing.unit || '份',
        status: editing.status ?? 1
      })
    } else {
      form.resetFields()
      form.setFieldsValue({ status: 1, unit: '份' })
    }
  }, [open, editing, form])

  const submit = async () => {
    const values = await form.validateFields()
    setSaving(true)
    try {
      if (editing) {
        await put('/admin/products/' + editing.id, values)
        message.success('商品已保存')
      } else {
        await post('/admin/products', values)
        message.success('商品已新增')
      }
      setOpen(false)
      load()
    } finally {
      setSaving(false)
    }
  }

  const toggle = async (row: ProductVO) => {
    const next = row.status === 1 ? 0 : 1
    await patch('/admin/products/' + row.id + '/status', { status: next })
    message.success(next === 1 ? '已上架' : '已下架')
    load()
  }

  const remove = async (row: ProductVO) => {
    try {
      await del('/admin/products/' + row.id)
      message.success('已删除')
      load()
    } catch {
      // 40901 的提示由 axios 拦截器统一弹出
    }
  }

  const columns: ColumnsType<ProductVO> = [
    {
      title: '商品', width: 260,
      render: (_: unknown, r: ProductVO) => (
        <div className="gp-prod-cell">
          <CoverImage
            src={r.coverImg || `/img/${r.id}.jpg`}
            alt={r.name}
            className="gp-prod-thumb"
            fallback={<span className="gp-prod-thumb gp-thumb-fallback">{r.name.slice(0, 1)}</span>}
          />
          <div>
            <div className="gp-prod-name">{r.name}</div>
            <div className="gp-prod-desc">{r.description || '暂无描述'}</div>
          </div>
        </div>
      )
    },
    { title: '分类', dataIndex: 'category', width: 110, render: (v: string) => <Tag bordered={false}>{v}</Tag> },
    {
      title: '原价', width: 110,
      render: (_: unknown, r: ProductVO) => <span className="gp-amount">¥{r.originPrice} / {r.unit || '份'}</span>
    },
    {
      title: '状态', width: 90,
      render: (_: unknown, r: ProductVO) => (
        r.status === 1
          ? <Tag bordered={false} color="green">上架中</Tag>
          : <Tag bordered={false} color="default">已下架</Tag>
      )
    },
    {
      title: '操作', width: 220,
      render: (_: unknown, r: ProductVO) => (
        <Space size={4}>
          <Button type="link" size="small" icon={<EditOutlined />} onClick={() => openEdit(r)}>编辑</Button>
          <Button type="link" size="small" onClick={() => toggle(r)}>
            {r.status === 1 ? '下架' : '上架'}
          </Button>
          <Popconfirm title="确定删除这个商品？" description="已被团购使用的商品不能删除" onConfirm={() => remove(r)}>
            <Button type="link" size="small" danger icon={<DeleteOutlined />}>删除</Button>
          </Popconfirm>
        </Space>
      )
    }
  ]

  return (
    <>
      <div className="gp-table-toolbar">
        <Input
          allowClear
          prefix={<SearchOutlined style={{ color: '#9aa7b5' }} />}
          placeholder="搜索商品名称"
          style={{ width: 240 }}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          onPressEnter={() => setQuery({ ...query, pageNum: 1, keyword })}
        />
        <Select<string>
          allowClear
          placeholder="全部分类"
          style={{ width: 150 }}
          value={query.category}
          options={categories.map((c) => ({ value: c.name, label: c.name + '（' + c.count + '）' }))}
          onChange={(v) => setQuery({ ...query, pageNum: 1, category: v })}
        />
        <Select<number>
          allowClear
          placeholder="全部状态"
          style={{ width: 130 }}
          value={query.status}
          options={[{ value: 1, label: '上架中' }, { value: 0, label: '已下架' }]}
          onChange={(v) => setQuery({ ...query, pageNum: 1, status: v })}
        />
        <Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>新增商品</Button>
        <span className="gp-section-desc">共 {total} 个商品</span>
      </div>

      <Table<ProductVO>
        rowKey="id"
        loading={loading}
        columns={columns}
        dataSource={rows}
        scroll={{ x: 900 }}
        pagination={{
          current: query.pageNum, pageSize: query.pageSize, total,
          showTotal: (t: number) => `共 ${t} 条`,
          onChange: (p, s) => setQuery({ ...query, pageNum: p, pageSize: s })
        }}
      />

      <Modal
        title={editing ? '编辑商品' : '新增商品'}
        open={open}
        onCancel={() => setOpen(false)}
        onOk={submit}
        confirmLoading={saving}
        okText="保存"
      >
        <Form form={form} layout="vertical">
          <Form.Item name="name" label="商品名称" rules={[{ required: true, message: '请输入商品名称' }]}>
            <Input placeholder="例如：本地小青菜" maxLength={64} />
          </Form.Item>
          <Row gutter={12}>
            <Col span={12}>
              <Form.Item name="category" label="分类" rules={[{ required: true, message: '请选择或输入分类' }]}>
                <AutoComplete
                  options={categories.map((c) => ({ value: c.name }))}
                  placeholder="选择已有分类或直接输入"
                  filterOption={(input, option) => (option?.value ?? '').includes(input)}
                />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="unit" label="计价单位">
                <Select options={['斤', '份', '袋', '盒', '瓶', '箱', '桶', '提', '卷'].map((u) => ({ value: u, label: u }))} />
              </Form.Item>
            </Col>
          </Row>
          <Row gutter={12}>
            <Col span={12}>
              <Form.Item name="originPrice" label="原价（元）" rules={[{ required: true, message: '请输入原价' }]}>
                <InputNumber min={0.01} precision={2} style={{ width: '100%' }} placeholder="0.00" />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="status" label="上架状态" valuePropName="checked" getValueFromEvent={(v) => (v ? 1 : 0)}>
                <Switch checkedChildren="上架" unCheckedChildren="下架" />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="coverImg" label="封面图地址">
            <Input placeholder="/img/41.jpg，留空则用首字占位" />
          </Form.Item>
          <Form.Item name="description" label="商品描述">
            <Input.TextArea rows={2} maxLength={255} placeholder="例如：本地直采，当日到点自提" />
          </Form.Item>
        </Form>
      </Modal>
    </>
  )
}

// ---------------------------------------------------------------------------
// 公告管理：发布 / 编辑 / 置顶 / 删除，首页取已发布的 5 条
// ---------------------------------------------------------------------------
function NoticeManage() {
  const [rows, setRows] = useState<NoticeVO[]>([])
  const [total, setTotal] = useState(0)
  const [query, setQuery] = useState<{ pageNum: number; pageSize: number; keyword?: string }>({ pageNum: 1, pageSize: 10 })
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [open, setOpen] = useState(false)
  const [editing, setEditing] = useState<NoticeVO | null>(null)
  const [form] = Form.useForm<NoticeForm>()

  const load = () => {
    setLoading(true)
    get<PageResult<NoticeVO>>('/admin/notices', { ...query })
      .then((d) => {
        setRows(d.list ?? [])
        setTotal(d.total ?? 0)
      })
      .finally(() => setLoading(false))
  }

  useEffect(load, [query])

  const openCreate = () => {
    setEditing(null)
    setOpen(true)
  }

  const openEdit = (row: NoticeVO) => {
    setEditing(row)
    setOpen(true)
  }

  useEffect(() => {
    if (!open) return
    if (editing) {
      form.setFieldsValue({
        title: editing.title,
        content: editing.content,
        topFlag: editing.topFlag,
        status: editing.status
      })
    } else {
      form.resetFields()
      form.setFieldsValue({ topFlag: 0, status: 1 })
    }
  }, [open, editing, form])

  const submit = async () => {
    const values = await form.validateFields()
    setSaving(true)
    try {
      if (editing) {
        await put('/admin/notices/' + editing.id, values)
        message.success('公告已保存')
      } else {
        await post('/admin/notices', values)
        message.success('公告已发布')
      }
      setOpen(false)
      load()
    } finally {
      setSaving(false)
    }
  }

  const remove = async (row: NoticeVO) => {
    try {
      await del('/admin/notices/' + row.id)
      message.success('已删除')
      load()
    } catch {
      // 错误提示由拦截器统一处理
    }
  }

  const columns: ColumnsType<NoticeVO> = [
    {
      title: '标题', width: 300,
      render: (_: unknown, r: NoticeVO) => (
        <div>
          <span className="gp-prod-name">{r.title}</span>
          {r.topFlag === 1 && <Tag color="orange" bordered={false} style={{ marginLeft: 8 }}>置顶</Tag>}
        </div>
      )
    },
    { title: '正文', dataIndex: 'content', ellipsis: true },
    {
      title: '状态', width: 100,
      render: (_: unknown, r: NoticeVO) => (
        r.status === 1
          ? <Tag bordered={false} color="green">已发布</Tag>
          : <Tag bordered={false} color="default">已下线</Tag>
      )
    },
    { title: '发布时间', width: 170, render: (_: unknown, r: NoticeVO) => fmtTime(r.createdAt) },
    {
      title: '操作', width: 160,
      render: (_: unknown, r: NoticeVO) => (
        <Space size={4}>
          <Button type="link" size="small" icon={<EditOutlined />} onClick={() => openEdit(r)}>编辑</Button>
          <Popconfirm title="确定删除这条公告？" onConfirm={() => remove(r)}>
            <Button type="link" size="small" danger icon={<DeleteOutlined />}>删除</Button>
          </Popconfirm>
        </Space>
      )
    }
  ]

  return (
    <>
      <div className="gp-table-toolbar">
        <Input
          allowClear
          prefix={<SearchOutlined style={{ color: '#9aa7b5' }} />}
          placeholder="搜索标题或正文"
          style={{ width: 240 }}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          onPressEnter={() => setQuery({ ...query, pageNum: 1, keyword })}
        />
        <Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>发布公告</Button>
        <span className="gp-section-desc">共 {total} 条公告</span>
      </div>

      <Table<NoticeVO>
        rowKey="id"
        loading={loading}
        columns={columns}
        dataSource={rows}
        scroll={{ x: 900 }}
        pagination={{
          current: query.pageNum, pageSize: query.pageSize, total,
          showTotal: (t: number) => `共 ${t} 条`,
          onChange: (p, s) => setQuery({ ...query, pageNum: p, pageSize: s })
        }}
      />

      <Modal
        title={editing ? '编辑公告' : '发布公告'}
        open={open}
        onCancel={() => setOpen(false)}
        onOk={submit}
        confirmLoading={saving}
        okText="保存"
      >
        <Form form={form} layout="vertical">
          <Form.Item name="title" label="标题" rules={[{ required: true, message: '请输入标题' }]}>
            <Input maxLength={100} placeholder="例如：本周团购时间调整" />
          </Form.Item>
          <Form.Item name="content" label="正文" rules={[{ required: true, message: '请输入正文' }]}>
            <Input.TextArea rows={4} maxLength={1000} placeholder="写给居民看的说明" />
          </Form.Item>
          <Row gutter={12}>
            <Col span={12}>
              <Form.Item name="topFlag" label="是否置顶" valuePropName="checked" getValueFromEvent={(v) => (v ? 1 : 0)}>
                <Switch checkedChildren="置顶" unCheckedChildren="普通" />
              </Form.Item>
            </Col>
            <Col span={12}>
              <Form.Item name="status" label="发布状态" valuePropName="checked" getValueFromEvent={(v) => (v ? 1 : 0)}>
                <Switch checkedChildren="发布" unCheckedChildren="下线" />
              </Form.Item>
            </Col>
          </Row>
        </Form>
      </Modal>
    </>
  )
}







// ---------------------------------------------------------------------------
// 优惠券管理：发行 / 编辑 / 上下架 / 删除，居民端领券后下单可抵扣
// ---------------------------------------------------------------------------
interface CouponFormValues {
  name: string
  threshold: number
  amount: number
  total: number
  range: [Dayjs, Dayjs]
  status: boolean
}

function CouponManage() {
  const [rows, setRows] = useState<CouponVO[]>([])
  const [total, setTotal] = useState(0)
  const [query, setQuery] = useState<{ pageNum: number; pageSize: number; keyword?: string; status?: number }>({
    pageNum: 1,
    pageSize: 10
  })
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [open, setOpen] = useState(false)
  const [editing, setEditing] = useState<CouponVO | null>(null)
  const [form] = Form.useForm<CouponFormValues>()

  const load = () => {
    setLoading(true)
    get<PageResult<CouponVO>>('/admin/coupons', { ...query })
      .then((d) => {
        setRows(d.list ?? [])
        setTotal(d.total ?? 0)
      })
      .finally(() => setLoading(false))
  }

  useEffect(load, [query])

  // 弹窗里的 Form 打开后才挂载，回填必须等 open 之后
  useEffect(() => {
    if (!open) return
    if (editing) {
      form.setFieldsValue({
        name: editing.name,
        threshold: editing.threshold,
        amount: editing.amount,
        total: editing.total,
        range: [dayjs(editing.startTime), dayjs(editing.endTime)],
        status: editing.status === 1
      })
    } else {
      form.resetFields()
      form.setFieldsValue({
        threshold: 0,
        amount: 3,
        total: 100,
        range: [dayjs(), dayjs().add(30, 'day')],
        status: true
      })
    }
  }, [open, editing, form])

  const submit = async () => {
    const v = await form.validateFields()
    const body: CouponForm = {
      name: v.name,
      threshold: v.threshold,
      amount: v.amount,
      total: v.total,
      startTime: v.range[0].format('YYYY-MM-DDTHH:mm:ss'),
      endTime: v.range[1].format('YYYY-MM-DDTHH:mm:ss'),
      status: v.status ? 1 : 0
    }
    setSaving(true)
    try {
      if (editing) {
        await put('/admin/coupons/' + editing.id, body)
        message.success('优惠券已保存')
      } else {
        await post('/admin/coupons', body)
        message.success('优惠券已发行')
      }
      setOpen(false)
      load()
    } finally {
      setSaving(false)
    }
  }

  const toggle = async (row: CouponVO) => {
    const next = row.status === 1 ? 0 : 1
    await patch('/admin/coupons/' + row.id + '/status', { status: next })
    message.success(next === 1 ? '已上架' : '已下架')
    load()
  }

  const remove = async (row: CouponVO) => {
    try {
      await del('/admin/coupons/' + row.id)
      message.success('已删除')
      load()
    } catch {
      // 有用户领取过的券删除会失败，提示由拦截器统一弹出
    }
  }

  const columns: ColumnsType<CouponVO> = [
    {
      title: '优惠券', width: 260,
      render: (_: unknown, r: CouponVO) => (
        <div>
          <div className="gp-prod-name">{r.name}</div>
          <div className="gp-prod-desc">
            {r.threshold > 0 ? `满 ¥${r.threshold} 可用` : '无门槛'}
          </div>
        </div>
      )
    },
    {
      title: '面额', width: 100,
      render: (_: unknown, r: CouponVO) => <span className="gp-amount">¥{r.amount}</span>
    },
    {
      title: '领取 / 总量', width: 130,
      render: (_: unknown, r: CouponVO) => `${r.received} / ${r.total}`
    },
    {
      title: '有效期', width: 220,
      render: (_: unknown, r: CouponVO) => (
        <span className="gp-prod-desc">
          {fmtTime(r.startTime)} ~ {fmtTime(r.endTime)}
        </span>
      )
    },
    {
      title: '状态', width: 90,
      render: (_: unknown, r: CouponVO) => (
        r.status === 1
          ? <Tag bordered={false} color="green">发放中</Tag>
          : <Tag bordered={false} color="default">已下架</Tag>
      )
    },
    {
      title: '操作', width: 200,
      render: (_: unknown, r: CouponVO) => (
        <Space size={4}>
          <Button type="link" size="small" icon={<EditOutlined />} onClick={() => { setEditing(r); setOpen(true) }}>编辑</Button>
          <Button type="link" size="small" onClick={() => toggle(r)}>{r.status === 1 ? '下架' : '上架'}</Button>
          <Popconfirm title="确定删除这张券？" description="已被领取的券请改为下架" onConfirm={() => remove(r)}>
            <Button type="link" size="small" danger icon={<DeleteOutlined />}>删除</Button>
          </Popconfirm>
        </Space>
      )
    }
  ]

  return (
    <>
      <div className="gp-table-toolbar">
        <Input
          allowClear
          prefix={<SearchOutlined style={{ color: '#9aa7b5' }} />}
          placeholder="搜索券名称"
          style={{ width: 220 }}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          onPressEnter={() => setQuery({ ...query, pageNum: 1, keyword })}
        />
        <Select<number>
          allowClear
          placeholder="全部状态"
          style={{ width: 130 }}
          value={query.status}
          options={[{ value: 1, label: '发放中' }, { value: 0, label: '已下架' }]}
          onChange={(v) => setQuery({ ...query, pageNum: 1, status: v })}
        />
        <Button type="primary" icon={<PlusOutlined />} onClick={() => { setEditing(null); setOpen(true) }}>
          发行优惠券
        </Button>
        <span className="gp-section-desc">共 {total} 张券</span>
      </div>

      <Table<CouponVO>
        rowKey="id"
        loading={loading}
        columns={columns}
        dataSource={rows}
        scroll={{ x: 1000 }}
        pagination={{
          current: query.pageNum, pageSize: query.pageSize, total,
          showTotal: (t: number) => `共 ${t} 条`,
          onChange: (p, s) => setQuery({ ...query, pageNum: p, pageSize: s })
        }}
      />

      <Modal
        title={editing ? '编辑优惠券' : '发行优惠券'}
        open={open}
        onCancel={() => setOpen(false)}
        onOk={submit}
        confirmLoading={saving}
        okText="保存"
      >
        <Form form={form} layout="vertical">
          <Form.Item name="name" label="券名称" rules={[{ required: true, message: '请输入券名称' }]}>
            <Input maxLength={32} placeholder="例如：满30减5元券" />
          </Form.Item>
          <Row gutter={12}>
            <Col span={8}>
              <Form.Item name="amount" label="面额（元）" rules={[{ required: true, message: '请输入面额' }]}>
                <InputNumber min={0.01} precision={2} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="threshold" label="使用门槛（元）" tooltip="0 表示无门槛">
                <InputNumber min={0} precision={2} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
            <Col span={8}>
              <Form.Item name="total" label="发行总量" rules={[{ required: true, message: '请输入总量' }]}>
                <InputNumber min={1} style={{ width: '100%' }} />
              </Form.Item>
            </Col>
          </Row>
          <Form.Item name="range" label="可领取 / 可使用时间" rules={[{ required: true, message: '请选择时间' }]}>
            <DatePicker.RangePicker showTime style={{ width: '100%' }} />
          </Form.Item>
          <Form.Item name="status" label="是否发放" valuePropName="checked">
            <Switch checkedChildren="发放中" unCheckedChildren="下架" />
          </Form.Item>
        </Form>
      </Modal>
    </>
  )
}

// ---------------------------------------------------------------------------
// 售后审核：居民申请 → 管理员通过（退款/回补库存/退券/作废佣金）或驳回
// ---------------------------------------------------------------------------
const REFUND_STATUS: Record<number, { text: string; color: string }> = {
  0: { text: '待审核', color: 'gold' },
  1: { text: '已通过', color: 'green' },
  2: { text: '已驳回', color: 'default' }
}

function RefundManage() {
  const [rows, setRows] = useState<RefundApplyVO[]>([])
  const [total, setTotal] = useState(0)
  const [query, setQuery] = useState<{ pageNum: number; pageSize: number; keyword?: string; status?: number }>({
    pageNum: 1,
    pageSize: 10
  })
  const [keyword, setKeyword] = useState('')
  const [loading, setLoading] = useState(false)
  const [auditing, setAuditing] = useState<RefundApplyVO | null>(null)
  const [pass, setPass] = useState(true)
  const [remark, setRemark] = useState('')
  const [saving, setSaving] = useState(false)

  const load = () => {
    setLoading(true)
    get<PageResult<RefundApplyVO>>('/admin/refunds', { ...query })
      .then((d) => {
        setRows(d.list ?? [])
        setTotal(d.total ?? 0)
      })
      .finally(() => setLoading(false))
  }

  useEffect(load, [query])

  const openAudit = (row: RefundApplyVO) => {
    setAuditing(row)
    setPass(true)
    setRemark('')
  }

  const submit = async () => {
    if (!auditing) return
    setSaving(true)
    try {
      await post('/admin/refunds/' + auditing.id + '/audit', { pass, remark })
      message.success(pass ? '已通过退款，订单已置为已退款' : '已驳回该申请')
      setAuditing(null)
      load()
    } finally {
      setSaving(false)
    }
  }

  const columns: ColumnsType<RefundApplyVO> = [
    {
      title: '订单号', width: 170,
      render: (_: unknown, r: RefundApplyVO) => (
        <span className="gp-order-no">GP{String(r.orderId).padStart(8, '0')}</span>
      )
    },
    { title: '商品', dataIndex: 'productName', width: 150 },
    { title: '居民', dataIndex: 'userName', width: 100, render: (v?: string) => v || '居民' },
    {
      title: '申请金额', width: 110,
      render: (_: unknown, r: RefundApplyVO) => <span className="gp-amount">¥{r.amount}</span>
    },
    { title: '原因', dataIndex: 'reason', ellipsis: true },
    {
      title: '状态', width: 100,
      render: (_: unknown, r: RefundApplyVO) => {
        const meta = REFUND_STATUS[r.status] ?? REFUND_STATUS[0]
        return <Tag bordered={false} color={meta.color}>{meta.text}</Tag>
      }
    },
    { title: '申请时间', width: 170, render: (_: unknown, r: RefundApplyVO) => fmtTime(r.createdAt) },
    {
      title: '操作', width: 130,
      render: (_: unknown, r: RefundApplyVO) =>
        r.status === 0 ? (
          <Button type="primary" size="small" onClick={() => openAudit(r)}>审核</Button>
        ) : (
          <span className="gp-prod-desc">{r.auditRemark || '-'}</span>
        )
    }
  ]

  return (
    <>
      <div className="gp-table-toolbar">
        <Input
          allowClear
          prefix={<SearchOutlined style={{ color: '#9aa7b5' }} />}
          placeholder="搜索商品或居民"
          style={{ width: 220 }}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
          onPressEnter={() => setQuery({ ...query, pageNum: 1, keyword })}
        />
        <Select<number>
          allowClear
          placeholder="全部状态"
          style={{ width: 140 }}
          value={query.status}
          options={[
            { value: 0, label: '待审核' },
            { value: 1, label: '已通过' },
            { value: 2, label: '已驳回' }
          ]}
          onChange={(v) => setQuery({ ...query, pageNum: 1, status: v })}
        />
        <span className="gp-section-desc">共 {total} 条申请</span>
      </div>

      <Table<RefundApplyVO>
        rowKey="id"
        loading={loading}
        columns={columns}
        dataSource={rows}
        scroll={{ x: 1050 }}
        pagination={{
          current: query.pageNum, pageSize: query.pageSize, total,
          showTotal: (t: number) => `共 ${t} 条`,
          onChange: (p, s) => setQuery({ ...query, pageNum: p, pageSize: s })
        }}
      />

      <Modal
        open={!!auditing}
        title="审核售后申请"
        okText="提交"
        onOk={submit}
        okButtonProps={{ loading: saving }}
        onCancel={() => setAuditing(null)}
      >
        <p>订单号：GP{String(auditing?.orderId ?? 0).padStart(8, '0')}</p>
        <p>商品：{auditing?.productName}</p>
        <p>居民：{auditing?.userName || '居民'}（{auditing?.pickupPointName}）</p>
        <p>申请金额：<b className="gp-amount">¥{auditing?.amount}</b></p>
        <p>申请原因：{auditing?.reason}</p>
        <div style={{ margin: '12px 0 8px' }}>
          <Radio.Group value={pass} onChange={(e) => setPass(e.target.value)}>
            <Radio.Button value={true}>通过退款</Radio.Button>
            <Radio.Button value={false}>驳回</Radio.Button>
          </Radio.Group>
        </div>
        <Input.TextArea
          rows={2}
          maxLength={200}
          placeholder="审核备注（通过时会写进退款记录）"
          value={remark}
          onChange={(e) => setRemark(e.target.value)}
        />
        {pass && (
          <p className="gp-section-desc" style={{ marginTop: 8 }}>
            通过后：订单变为已退款、退款流水入账、活动库存回补、优惠券退还给居民、该单团长佣金作废。
          </p>
        )}
      </Modal>
    </>
  )
}
