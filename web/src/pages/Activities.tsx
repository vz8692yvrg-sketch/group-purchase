import { useEffect, useState } from 'react'
import { Card, Input, Select, Tag, Button, Row, Col, Progress, Spin, Empty, Pagination, Modal } from 'antd'
import { EnvironmentOutlined, TeamOutlined, FireFilled, AppstoreOutlined, SoundOutlined } from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import CoverImage, { coverUrlOf } from '../components/CoverImage'
import Countdown from '../components/Countdown'
import { get } from '../api'
import type { ActivityQuery, ActivityVO, CategoryVO, NoticeVO, PageResult, PickupPointOption } from '../types'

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

export default function Activities() {
  const navigate = useNavigate()
  const [rows, setRows] = useState<ActivityVO[]>([])
  const [total, setTotal] = useState(0)
  const [loading, setLoading] = useState(false)
  const [query, setQuery] = useState<ActivityQuery>({ pageNum: 1, pageSize: 8, keyword: '', status: undefined })
  const [categories, setCategories] = useState<CategoryVO[]>([])
  const [points, setPoints] = useState<PickupPointOption[]>([])
  const [notices, setNotices] = useState<NoticeVO[]>([])
  const [noticeOpen, setNoticeOpen] = useState(false)

  useEffect(() => {
    get<CategoryVO[]>('/products/categories').then(setCategories).catch(() => setCategories([]))
    get<PickupPointOption[]>('/activities/pickup-points').then(setPoints).catch(() => setPoints([]))
    get<NoticeVO[]>('/notices', { limit: 5 }).then(setNotices).catch(() => setNotices([]))
  }, [])

  const load = async (q: ActivityQuery) => {
    setLoading(true)
    try {
      const data = await get<PageResult<ActivityVO>>('/activities', { ...q })
      setRows(data.list ?? [])
      setTotal(data.total ?? 0)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load(query)
  }, [query])

  // 当前选中的自提点，用于列表头提示与「看全部」快捷清空
  const selectedPoint = points.find((p) => p.id === query.pickupPointId)

  return (
    <div>
      <section className="gp-hero">
        <span className="gp-hero-eyebrow"><FireFilled /> 今日鲜 · 正在开团</span>
        <h1 className="gp-hero-title">今天拼一单，新鲜不贵</h1>
        <p className="gp-hero-subtitle">
          团长每日精选好物，限时开团、限量供应，倒计时内随时参团，抢完即止；凑够成团人数即成团，成团后凭核销码到自提点取货。
        </p>
        <div className="gp-hero-actions">
          <Input.Search
            placeholder="搜索想拼的商品"
            allowClear
            size="large"
            onSearch={(v) => setQuery({ ...query, pageNum: 1, keyword: v })}
          />
          <Select<number>
            placeholder="全部状态"
            allowClear
            size="large"
            style={{ width: 140 }}
            value={query.status}
            options={Object.entries(STATUS).map(([k, v]) => ({ value: Number(k), label: v.text }))}
            onChange={(v) => setQuery({ ...query, pageNum: 1, status: v })}
          />
          <Select<number>
            placeholder="全部自提点"
            allowClear
            size="large"
            className="gp-hero-point"
            value={query.pickupPointId}
            /* 弹层按内容宽度展开，别把「（N 场）」截成省略号 */
            popupMatchSelectWidth={false}
            options={points.map((p) => ({ value: p.id, label: `${p.name}（${p.activityCount} 场）` }))}
            onChange={(v) => setQuery({ ...query, pageNum: 1, pickupPointId: v })}
          />
        </div>
      </section>

      {notices.length > 0 && (
        <div className="gp-notice-bar" onClick={() => setNoticeOpen(true)}>
          <span className="gp-notice-tag"><SoundOutlined /> 公告</span>
          <span className="gp-notice-text">
            {notices[0].topFlag === 1 && <b className="gp-notice-top">置顶</b>}
            {notices[0].title}
          </span>
          <span className="gp-notice-more">查看全部 {notices.length} 条</span>
        </div>
      )}

      <div className="gp-cat-row">
        <button
          type="button"
          className={'gp-cat' + (query.category ? '' : ' active')}
          onClick={() => setQuery({ ...query, pageNum: 1, category: undefined })}
        >
          全部
        </button>
        {categories.map((c) => (
          <button
            type="button"
            key={c.name}
            className={'gp-cat' + (query.category === c.name ? ' active' : '')}
            onClick={() => setQuery({ ...query, pageNum: 1, category: c.name })}
          >
            {c.name}
            <span className="gp-cat-count">{c.count}</span>
          </button>
        ))}
      </div>

      <div className="gp-section-head">
        <div>
          <div className="gp-section-title"><AppstoreOutlined style={{ color: '#ff6b35', marginRight: 8 }} />在拼团购</div>
          <div className="gp-section-desc">
            {selectedPoint
              ? <>只看「{selectedPoint.name}」的团购，<a onClick={() => setQuery({ ...query, pageNum: 1, pickupPointId: undefined })}>看全部自提点</a></>
              : '倒计时结束即截单，售完即止'}
          </div>
        </div>
        <span className="gp-section-desc">共 {total} 场</span>
      </div>

      <Spin spinning={loading}>
        {rows.length === 0 && !loading ? (
          <Empty description="暂无符合条件的团购，换个关键字试试" style={{ padding: '48px 0' }} />
        ) : (
          <Row gutter={[20, 20]}>
            {rows.map((r) => {
              const meta = STATUS[r.status] ?? STATUS[0]
              const percent = Math.min(100, Math.round((r.sold / Math.max(r.stock, 1)) * 100))
              return (
                <Col xs={24} sm={12} lg={8} xl={6} key={r.id}>
                  <Card
                    className="gp-activity-card"
                    styles={{ body: { padding: 0 } }}
                    onClick={() => navigate('/activities/' + r.id)}
                  >
                    <div className="gp-cover">
                      <CoverImage
                        src={coverUrlOf(r)}
                        alt={r.productName}
                        className="gp-cover-img"
                        fallback={
                          <>
                            <span className={`gp-cover-bg ${toneOf(r.id)}`} />
                            <span className="gp-cover-char">{(r.productName ?? '鲜').slice(0, 1)}</span>
                          </>
                        }
                      />
                      <span className="gp-cover-badge">
                        {r.status === 1 ? (
                          <span className="gp-cover-timer">
                            <Countdown target={r.endTime} prefix="剩" />
                          </span>
                        ) : (
                          <Tag bordered={false} color={meta.color} style={{ fontWeight: 600 }}>{meta.text}</Tag>
                        )}
                      </span>
                      <span className="gp-cover-sold">已售 {r.sold} / {r.stock}</span>
                    </div>
                    <div style={{ padding: '18px 20px 20px' }}>
                      <h3 className="gp-activity-name">{r.productName}</h3>
                      <div className="gp-activity-meta">
                        <EnvironmentOutlined />
                        <span>{r.pickupPointName}</span>
                      </div>
                      <div className="gp-price-row">
                        <span className="gp-price"><span className="gp-price-symbol">¥</span>{r.groupPrice}</span>
                        <span className="gp-price-origin">¥{r.originPrice}</span>
                        <span className="gp-price-unit">/ 份</span>
                      </div>
                      <Progress percent={percent} showInfo={false} size="small" strokeColor={{ '0%': '#ffb25c', '100%': '#ff5f6d' }} />
                      <div className="gp-card-foot">
                        <span className="gp-activity-meta">
                          <TeamOutlined /> 限量 {r.stock} 件 · 剩 {Math.max(0, r.stock - r.sold)} 件
                        </span>
                        <Button
                          type="primary"
                          size="small"
                          disabled={r.status !== 1 || r.sold >= r.stock}
                        >
                          {r.status === 1
                            ? r.sold >= r.stock ? '已抢完' : '去参团'
                            : r.status === 0 ? '未开始' : STATUS[r.status]?.text ?? '已结束'}
                        </Button>
                      </div>
                    </div>
                  </Card>
                </Col>
              )
            })}
          </Row>
        )}
      </Spin>

      {total > 0 && (
        <div style={{ display: 'flex', justifyContent: 'center', marginTop: 28 }}>
          <Pagination
            current={query.pageNum}
            pageSize={query.pageSize}
            total={total}
            showSizeChanger={false}
            showTotal={(t) => `共 ${t} 条`}
            onChange={(p) => setQuery({ ...query, pageNum: p })}
          />
        </div>
      )}

      <Modal
        title="平台公告"
        open={noticeOpen}
        onCancel={() => setNoticeOpen(false)}
        footer={<Button onClick={() => setNoticeOpen(false)}>知道了</Button>}
      >
        {notices.map((n) => (
          <div className="gp-notice-item" key={n.id}>
            <div className="gp-notice-item-title">
              {n.topFlag === 1 && <Tag color="orange" bordered={false}>置顶</Tag>}
              {n.title}
            </div>
            <div className="gp-notice-item-body">{n.content}</div>
          </div>
        ))}
      </Modal>
    </div>
  )
}
