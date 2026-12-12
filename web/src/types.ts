import type { Dayjs } from 'dayjs'

/** 统一响应体：{ code, message, data }，code = 0 表示成功 */
export interface Result<T> {
  code: number
  message: string
  data: T
}

/** 分页结果：PageHelper 的 PageInfo 只有 total / pages / list */
export interface PageResult<T> {
  total: number
  pages: number
  list: T[]
}

export type Role = 'RESIDENT' | 'LEADER' | 'ADMIN'

export interface LoginResult {
  userId: number
  username: string
  realName?: string
  /** 头像地址：/uploads/xxx.png */
  avatar?: string
  accessToken: string
  refreshToken: string
  roles: Role[]
}

/** 个人中心资料 */
export interface UserProfileVO {
  userId: number
  username: string
  realName?: string
  phone?: string
  avatar?: string
  roles: Role[]
  createdAt?: string
}

export interface ProfileUpdateForm {
  username: string
  realName?: string
  phone?: string
  avatar?: string
}

export interface PasswordChangeForm {
  oldPassword: string
  newPassword: string
  confirmPassword: string
}

export interface LoginForm {
  username: string
  password: string
}

export interface RegisterForm {
  username: string
  password: string
  realName?: string
  phone?: string
}

export interface ProductVO {
  id: number
  name: string
  originPrice: number
  category?: string
  coverImg?: string
  description?: string
  /** 计价单位：斤 / 份 / 袋 */
  unit?: string
  /** 1 上架 0 下架 */
  status?: number
}

export interface CategoryVO {
  name: string
  count: number
}

export interface ProductForm {
  name: string
  coverImg?: string
  originPrice: number
  category: string
  description?: string
  unit?: string
  status: number
}

export interface ProductQuery extends PageQuery {
  category?: string
  keyword?: string
  status?: number
}

export interface NoticeVO {
  id: number
  title: string
  content: string
  /** 1 置顶 */
  topFlag: number
  /** 1 发布 0 下线 */
  status: number
  createdAt: string
}

export interface NoticeForm {
  title: string
  content: string
  topFlag: number
  status: number
}

/** 分拣单：一场团购要备多少货、谁还没取 */
export interface SortingVO {
  activityId: number
  productName: string
  coverImg?: string
  pickupPointName: string
  status: number
  startTime: string
  endTime: string
  totalQuantity: number
  orderCount: number
  pendingCount: number
  verifiedCount: number
  rows: SortingRowVO[]
}

export interface SortingRowVO {
  orderId: number
  orderNo: string
  verifyCode: string
  userName?: string
  phone?: string
  quantity: number
  /** 2 待提货 3 已核销 */
  status: number
  payTime?: string
}

/** 参团成员（详情页头像墙，昵称已脱敏） */
export interface ParticipantVO {
  name: string
  avatar?: string
}

export interface ActivityVO {
  id: number
  productId: number
  productName: string
  /** 商品封面图地址（product.cover_img），前端放在 web/public/img 下 */
  coverImg?: string
  /** 商品分类，首页按分类筛选 */
  category?: string
  groupPrice: number
  originPrice: number
  targetCount: number
  limitPerUser: number
  stock: number
  sold: number
  /** 活动状态：0 待开始 / 1 进行中 / 2 已结束 / 3 已终止 */
  status: number
  /** 已支付订单数，用于展示「谁在这个团里」，不构成成团门槛 */
  paidCount?: number
  pickupPointId?: number
  pickupPointName: string
  /** 发起该活动的团长（自提点绑定团长） */
  leaderId?: number
  leaderName?: string
  startTime: string
  endTime: string
  /** 服务器时间（毫秒），详情接口返回，用于校准限时倒计时 */
  serverTime?: number
}

export interface ActivityQuery {
  pageNum: number
  pageSize: number
  keyword?: string
  status?: number
  category?: string
  /** scope=mine：只查当前登录团长自己发起的活动 */
  scope?: string
  leaderId?: number
  /** 只看某个自提点开的团 */
  pickupPointId?: number
}

/** 居民端筛选下拉用的自提点选项 */
export interface PickupPointOption {
  id: number
  name: string
  activityCount: number
}

/** 团长 / 管理员订单列表的查询条件 */
export interface OrderManageQuery extends PageQuery {
  status?: number
  activityId?: number
  keyword?: string
}

export interface PageQuery {
  pageNum: number
  pageSize: number
}

export interface OrderVO {
  id: number
  orderNo: string
  activityId?: number
  productName: string
  /** 下单居民 / 负责自提点的团长（团长、管理员列表使用） */
  userName?: string
  leaderName?: string
  quantity: number
  amount: number
  /** 优惠券抵扣金额，0 表示没用券 */
  discountAmount?: number
  /** 订单状态：0 待支付 / 1 已支付 / 2 待提货 / 3 已核销 / 4 已取消 / 5 已退款 */
  status: number
  /** 售后状态：null 未申请 / 0 待审核 / 1 已通过 / 2 已驳回 */
  refundStatus?: number | null
  /** 核销码（待提货订单由团长核销时使用） */
  verifyCode?: string
  createdAt: string
}

export interface OrderDetailVO extends OrderVO {
  pickupPointName?: string
  payTime?: string
  verifyTime?: string
}

/** 团长待核销任务：订单 + 核销码 */
export interface VerifyTaskVO extends OrderVO {
  verifyCode: string
}

export interface LeaderRankVO {
  leaderId: number
  leaderName: string
  pointName: string
  activityCount: number
  orderCount: number
  gmv: number
  verifyRate: number
}

export interface StatsOverviewVO {
  activityTotal: number
  successCount: number
  failCount: number
  gmv: number
  refundAmount: number
  paidOrders: number
}

export interface CreateActivityForm {
  productId: number
  /** 商品来源：platform 平台已有商品 / new 团长自己上架的新商品 */
  source?: 'platform' | 'new'
  /** 团长自建商品字段（source=new 时必填） */
  newName?: string
  newCategory?: string
  newUnit?: string
  newOriginPrice?: number
  newDescription?: string
  newCoverImg?: string
  /** 团长上传的活动封面，为空用商品封面 */
  coverImg?: string
  groupPrice: number
  targetCount: number
  limitPerUser: number
  stock: number
  /** 开团时间 */
  startAt: Dayjs
  /** 限时时长（小时），结束时间 = 开团时间 + 时长 */
  hours: number
}

/* ---------------- 优惠券 ---------------- */
export interface CouponVO {
  id: number
  name: string
  threshold: number
  amount: number
  total: number
  received: number
  remain?: number
  receivedFlag?: boolean
  startTime: string
  endTime: string
  status: number
  createdAt?: string
}

export interface CouponForm {
  name: string
  threshold: number
  amount: number
  total: number
  startTime?: string
  endTime?: string
  status: number
}

export interface UserCouponVO {
  id: number
  couponId: number
  name: string
  threshold: number
  amount: number
  /** 0 未使用 1 已使用 2 已过期 */
  status: number
  orderId?: number
  receivedAt?: string
  usedAt?: string
  endTime?: string
  expired?: boolean
}

/* ---------------- 售后 ---------------- */
export interface RefundApplyVO {
  id: number
  orderId: number
  userId: number
  activityId: number
  amount: number
  reason: string
  /** 0 待审核 1 已通过 2 已驳回 */
  status: number
  auditBy?: number
  auditTime?: string
  auditRemark?: string
  createdAt: string
  verifyCode?: string
  orderStatus?: number
  productName?: string
  userName?: string
  pickupPointName?: string
}

/* ---------------- 团长佣金 ---------------- */
export interface CommissionVO {
  id: number
  orderId: number
  activityId: number
  leaderUserId?: number
  leaderName?: string
  productName?: string
  verifyCode?: string
  orderAmount: number
  rate: number
  amount: number
  /** 0 待结算 1 已结算 2 已作废 */
  status: number
  createdAt: string
  settledAt?: string
}

export interface CommissionSummaryVO {
  pendingAmount: number
  settledAmount: number
  voidAmount: number
  orderCount: number
  leaderName?: string
  totalAmount?: number
}

/* ---------------- 自提点 ---------------- */
export interface PickupPointVO {
  id: number
  name: string
  address: string
  leaderUserId?: number
  leaderName?: string
  leaderUsername?: string
  leaderPhone?: string
  /** 1 营业 / 0 停用 */
  status: number
  /** 佣金比例（0~0.5），仅管理员可修改 */
  commissionRate: number
}

export interface PickupPointForm {
  name: string
  address: string
}

/* ---------------- 后台用户管理 ---------------- */
export interface AdminUserVO {
  id: number
  username: string
  realName?: string
  phone?: string
  avatar?: string
  /** 1 正常 / 0 禁用 */
  status: number
  roles: Role[]
  createdAt?: string
}


