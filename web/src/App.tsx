import { useEffect, useState } from 'react'
import { Button, Tag } from 'antd'
import {
  ShopOutlined, ProfileOutlined, TeamOutlined, BarChartOutlined, LogoutOutlined, GiftOutlined
} from '@ant-design/icons'
import { Routes, Route, Navigate, NavLink, useNavigate } from 'react-router-dom'
import Login from './pages/Login'
import Activities from './pages/Activities'
import ActivityDetail from './pages/ActivityDetail'
import Orders from './pages/Orders'
import Leader from './pages/Leader'
import Admin from './pages/Admin'
import Coupons from './pages/Coupons'
import Profile from './pages/Profile'
import { TOKEN_KEY, USER_KEY, AUTH_EVENT, currentUser, hasRole, notifyAuthChange } from './api'
import type { Role } from './types'

const ROLE_LABEL: Record<Role, string> = {
  RESIDENT: '居民',
  LEADER: '团长',
  ADMIN: '管理员'
}

function Shell() {
  const navigate = useNavigate()
  const user = currentUser()

  // 三种角色进入系统后的首页不同：管理员 → 后台管理，团长 → 团长工作台，居民 → 团购活动
  const isAdmin = hasRole('ADMIN')
  const isLeader = hasRole('LEADER')
  const isResident = hasRole('RESIDENT')
  const home = isAdmin ? '/admin' : isLeader ? '/leader' : isResident ? '/activities' : '/profile'

  const logout = () => {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
    notifyAuthChange()
    navigate('/login', { replace: true })
  }

  const navClass = ({ isActive }: { isActive: boolean }) =>
    'gp-nav-item' + (isActive ? ' active' : '')

  const initial = (user?.realName || user?.username || 'U').slice(0, 1)

  return (
    <div>
      <header className="gp-header">
        <div className="gp-logo" onClick={() => navigate(home)}>
          <span className="gp-logo-mark">鲜</span>
          <span className="gp-logo-text">邻里鲜拼</span>
        </div>

        <nav className="gp-nav">
          {/* 角色边界：居民只管购物，团长只管本点位履约，管理员只管平台运营，互不串门 */}
          {isResident && (
            <NavLink to="/activities" className={navClass}>
              <ShopOutlined />
              <span className="gp-nav-label">团购活动</span>
            </NavLink>
          )}
          {isLeader && (
            <NavLink to="/leader" className={navClass}>
              <TeamOutlined />
              <span className="gp-nav-label">团长工作台</span>
            </NavLink>
          )}
          {isResident && (
            <NavLink to="/coupons" className={navClass}>
              <GiftOutlined />
              <span className="gp-nav-label">优惠券</span>
            </NavLink>
          )}
          {isResident && (
            <NavLink to="/orders" className={navClass}>
              <ProfileOutlined />
              <span className="gp-nav-label">我的订单</span>
            </NavLink>
          )}
          {isAdmin && (
            <NavLink to="/admin" className={navClass}>
              <BarChartOutlined />
              <span className="gp-nav-label">后台管理</span>
            </NavLink>
          )}
        </nav>

        <div className="gp-user">
          <div className="gp-user-info" onClick={() => navigate('/profile')} title="个人中心">
            {user?.avatar ? (
              <img className="gp-avatar gp-avatar-img" src={user.avatar} alt="头像" />
            ) : (
              <span className="gp-avatar">{initial}</span>
            )}
            <span className="gp-username">{user?.realName || user?.username}</span>
          </div>
          {(user?.roles ?? []).map((r) => (
            <Tag className="gp-role-tag" color="orange" key={r} bordered={false}>
              {ROLE_LABEL[r]}
            </Tag>
          ))}
          <Button className="gp-logout" type="text" icon={<LogoutOutlined />} onClick={logout}>
            <span className="gp-logout-label">退出</span>
          </Button>
        </div>
      </header>

      <main className="gp-content">
        <Routes>
          {/* 购物相关页面仅居民可进；团长 / 管理员直接敲 URL 也会被弹回各自首页 */}
          <Route path="/activities" element={isResident ? <Activities /> : <Navigate to={home} />} />
          <Route path="/activities/:id" element={isResident ? <ActivityDetail /> : <Navigate to={home} />} />
          <Route path="/orders" element={isResident ? <Orders /> : <Navigate to={home} />} />
          <Route path="/coupons" element={isResident ? <Coupons /> : <Navigate to={home} />} />
          <Route path="/profile" element={<Profile />} />
          <Route path="/leader" element={isLeader ? <Leader /> : <Navigate to={home} />} />
          <Route path="/admin" element={isAdmin ? <Admin /> : <Navigate to={home} />} />
          <Route path="*" element={<Navigate to={home} />} />
        </Routes>
      </main>
    </div>
  )
}

export default function App() {
  // 登录态要跟着 localStorage 走：登录页写入令牌后广播事件，这里重新渲染，路由才不会把用户弹回登录页
  const [token, setToken] = useState<string | null>(() => localStorage.getItem(TOKEN_KEY))

  useEffect(() => {
    const sync = () => setToken(localStorage.getItem(TOKEN_KEY))
    window.addEventListener(AUTH_EVENT, sync)
    window.addEventListener('storage', sync)
    return () => {
      window.removeEventListener(AUTH_EVENT, sync)
      window.removeEventListener('storage', sync)
    }
  }, [])

  return (
    <Routes>
      <Route path="/login" element={token ? <Navigate to="/" replace /> : <Login />} />
      <Route path="/*" element={token ? <Shell /> : <Navigate to="/login" replace />} />
    </Routes>
  )
}

