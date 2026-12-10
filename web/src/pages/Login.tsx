import { useState } from 'react'
import { Card, Form, Input, Button, Tabs, message } from 'antd'
import {
  UserOutlined, LockOutlined, SmileOutlined, PhoneOutlined,
  ThunderboltFilled, SafetyCertificateFilled, GiftFilled
} from '@ant-design/icons'
import { useNavigate } from 'react-router-dom'
import { post, TOKEN_KEY, USER_KEY, notifyAuthChange } from '../api'
import type { LoginForm, LoginResult, RegisterForm } from '../types'

export default function Login() {
  const navigate = useNavigate()
  const [loading, setLoading] = useState(false)
  const [tab, setTab] = useState('login')

  const onLogin = async (values: LoginForm) => {
    setLoading(true)
    try {
      const data = await post<LoginResult>('/auth/login', values)
      localStorage.setItem(TOKEN_KEY, data.accessToken)
      localStorage.setItem(USER_KEY, JSON.stringify(data))
      // 先广播登录态，再按角色进各自的首页；顺序反了会被路由守卫弹回登录页
      notifyAuthChange()
      const roles = data.roles ?? []
      const home = roles.includes('ADMIN') ? '/admin' : roles.includes('LEADER') ? '/leader' : '/activities'
      message.success('登录成功，欢迎回来')
      navigate(home, { replace: true })
    } finally {
      setLoading(false)
    }
  }

  const onRegister = async (values: RegisterForm) => {
    setLoading(true)
    try {
      await post<number>('/auth/register', values)
      message.success('注册成功，请登录')
      setTab('login')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="gp-login">
      <aside className="gp-login-brand">
        <div className="gp-login-brand-inner">
          <div className="gp-logo">
            <span className="gp-logo-mark" style={{ background: 'rgba(255,255,255,0.22)' }}>鲜</span>
            <span style={{ fontSize: 18, fontWeight: 800, letterSpacing: 1 }}>邻里鲜拼 · 社区团购</span>
          </div>
          <h1 className="gp-login-headline">
            邻里拼一单<br />新鲜到家门口
          </h1>
          <p className="gp-login-lead">
            团长开团、居民拼单、到点自提。今天下单，明天就能尝到来自产地的新鲜。
          </p>
          <div className="gp-login-points">
            <span className="gp-login-point"><ThunderboltFilled /> 今日开团 · 满员即成团</span>
            <span className="gp-login-point"><SafetyCertificateFilled /> 一人一单 · 库存公平</span>
            <span className="gp-login-point"><GiftFilled /> 团长核销 · 到点自提</span>
          </div>
        </div>
        <div className="gp-login-foot">© {new Date().getFullYear()} 邻里鲜拼 · 校园社区团购实训项目</div>
      </aside>

      <main className="gp-login-panel">
        <Card className="gp-login-card">
          <h2 className="gp-login-title">欢迎回来 👋</h2>
          <p className="gp-login-sub">登录后即可参与今日团购、查看订单与提货码</p>
          <Tabs
            activeKey={tab}
            onChange={setTab}
            items={[
              {
                key: 'login',
                label: '登录',
                children: (
                  <Form<LoginForm> onFinish={onLogin} initialValues={{ username: 'user03', password: '123456' }}>
                    <Form.Item name="username" rules={[{ required: true, message: '请输入用户名' }]}>
                      <Input size="large" prefix={<UserOutlined />} placeholder="用户名" autoComplete="username" />
                    </Form.Item>
                    <Form.Item name="password" rules={[{ required: true, message: '请输入密码' }]}>
                      <Input.Password size="large" prefix={<LockOutlined />} placeholder="密码" autoComplete="current-password" />
                    </Form.Item>
                    <Button type="primary" htmlType="submit" block size="large" loading={loading}>登录</Button>
                  </Form>
                )
              },
              {
                key: 'register',
                label: '注册',
                children: (
                  <Form<RegisterForm> onFinish={onRegister}>
                    <Form.Item name="username" rules={[{ required: true, message: '请输入用户名' }]}>
                      <Input size="large" prefix={<UserOutlined />} placeholder="用户名" />
                    </Form.Item>
                    <Form.Item name="password" rules={[{ required: true, min: 6, message: '密码至少 6 位' }]}>
                      <Input.Password size="large" prefix={<LockOutlined />} placeholder="密码（至少 6 位）" />
                    </Form.Item>
                    <Form.Item name="realName">
                      <Input size="large" prefix={<SmileOutlined />} placeholder="真实姓名（选填）" />
                    </Form.Item>
                    <Form.Item name="phone">
                      <Input size="large" prefix={<PhoneOutlined />} placeholder="手机号（选填）" />
                    </Form.Item>
                    <Button type="primary" htmlType="submit" block size="large" loading={loading}>注册为居民</Button>
                  </Form>
                )
              }
            ]}
          />
          <div className="gp-login-hint">
            演示账号：<b>user03</b>（居民）/ <b>leader01</b>（团长）/ <b>admin</b>（管理员）<br />
            密码均为 <b>123456</b>
          </div>
        </Card>
      </main>
    </div>
  )
}
