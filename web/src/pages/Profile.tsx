import { useEffect, useState } from 'react'
import { Card, Col, Form, Input, Row, Tabs, Tag, Button, message, Avatar } from 'antd'
import { UserOutlined } from '@ant-design/icons'
import ImageUpload from '../components/ImageUpload'
import { USER_KEY, currentUser, get, notifyAuthChange, put } from '../api'
import { fmtTime } from '../constants'
import type { PasswordChangeForm, ProfileUpdateForm, Role, UserProfileVO } from '../types'

const ROLE_LABEL: Record<Role, string> = {
  RESIDENT: '居民',
  LEADER: '团长',
  ADMIN: '管理员'
}

export default function Profile() {
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [profile, setProfile] = useState<UserProfileVO | null>(null)
  const [profileForm] = Form.useForm<ProfileUpdateForm>()
  const [pwdForm] = Form.useForm<PasswordChangeForm>()

  const load = async () => {
    setLoading(true)
    try {
      const data = await get<UserProfileVO>('/users/profile')
      setProfile(data)
      profileForm.setFieldsValue({
        username: data.username,
        realName: data.realName,
        phone: data.phone,
        avatar: data.avatar
      })
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  /** 资料保存后同步本地登录态，右上角头像与昵称立即刷新 */
  const syncLocal = (data: ProfileUpdateForm) => {
    const current = currentUser()
    if (!current) return
    const next = {
      ...current,
      username: data.username,
      realName: data.realName,
      avatar: data.avatar
    }
    localStorage.setItem(USER_KEY, JSON.stringify(next))
    notifyAuthChange()
  }

  const saveProfile = async (values: ProfileUpdateForm) => {
    setSaving(true)
    try {
      await put<null>('/users/profile', {
        username: values.username,
        realName: values.realName,
        phone: values.phone,
        avatar: values.avatar || null
      })
      syncLocal(values)
      message.success('资料已保存')
      await load()
    } finally {
      setSaving(false)
    }
  }

  const changePassword = async (values: PasswordChangeForm) => {
    setSaving(true)
    try {
      await put<null>('/users/password', {
        oldPassword: values.oldPassword,
        newPassword: values.newPassword
      })
      message.success('密码已修改，下次登录请使用新密码')
      pwdForm.resetFields()
    } finally {
      setSaving(false)
    }
  }

  const initial = (profile?.realName || profile?.username || 'U').slice(0, 1)

  return (
    <div>
      <div className="gp-page-head">
        <div>
          <h2 className="gp-page-title">个人中心</h2>
          <p className="gp-page-sub">修改头像、昵称与登录密码，头像会同步显示在页面右上角</p>
        </div>
      </div>

      <Row gutter={[16, 16]}>
        <Col xs={24} md={8}>
          <Card className="gp-page-card" loading={loading}>
            <div className="gp-profile-card">
              {profile?.avatar ? (
                <Avatar size={96} src={profile.avatar} className="gp-profile-avatar" />
              ) : (
                <Avatar size={96} className="gp-profile-avatar gp-profile-avatar-text">
                  {initial}
                </Avatar>
              )}
              <div className="gp-profile-name">{profile?.realName || profile?.username}</div>
              <div className="gp-profile-sub">@{profile?.username}</div>
              <div className="gp-profile-tags">
                {(profile?.roles ?? []).map((r) => (
                  <Tag color="orange" bordered={false} key={r}>{ROLE_LABEL[r]}</Tag>
                ))}
              </div>
              <div className="gp-profile-meta">
                <span>{profile?.phone ? '已绑定手机号' : '未绑定手机号'}</span>
                <span>注册于 {profile?.createdAt ? fmtTime(profile.createdAt) : '-'}</span>
              </div>
            </div>
          </Card>
        </Col>

        <Col xs={24} md={16}>
          <Card className="gp-tabs-card" loading={loading}>
            <Tabs
              items={[
                {
                  key: 'basic',
                  label: '基本资料',
                  children: (
                    <Form<ProfileUpdateForm>
                      form={profileForm}
                      layout="vertical"
                      style={{ maxWidth: 480 }}
                      onFinish={saveProfile}
                    >
                      <Form.Item label="头像">
                        <Form.Item name="avatar" noStyle>
                          <ImageUpload size={88} shape="circle" placeholder="上传头像" />
                        </Form.Item>
                        <div className="gp-section-desc" style={{ marginTop: 8 }}>
                          支持 jpg / png / webp，不超过 5MB
                        </div>
                      </Form.Item>
                      <Form.Item
                        name="username"
                        label="登录用户名"
                        rules={[
                          { required: true, message: '请输入用户名' },
                          { min: 3, max: 20, message: '用户名长度 3-20 位' },
                          { pattern: /^[A-Za-z0-9_]+$/, message: '只能包含字母、数字和下划线' }
                        ]}
                        extra="用户名用于登录，修改后请用新用户名登录"
                      >
                        <Input size="large" prefix={<UserOutlined />} />
                      </Form.Item>
                      <Form.Item name="realName" label="昵称" rules={[{ max: 20, message: '昵称最多 20 个字' }]}>
                        <Input size="large" placeholder="显示在订单与团长列表里" />
                      </Form.Item>
                      <Form.Item
                        name="phone"
                        label="手机号"
                        rules={[{ pattern: /^1[3-9]\d{9}$/, message: '请输入 11 位手机号' }]}
                        extra="用于自提点联系，可留空"
                      >
                        <Input size="large" placeholder="选填" />
                      </Form.Item>
                      <Button type="primary" size="large" htmlType="submit" loading={saving}>
                        保存资料
                      </Button>
                    </Form>
                  )
                },
                {
                  key: 'password',
                  label: '修改密码',
                  children: (
                    <Form<PasswordChangeForm>
                      form={pwdForm}
                      layout="vertical"
                      style={{ maxWidth: 420 }}
                      onFinish={changePassword}
                    >
                      <Form.Item
                        name="oldPassword"
                        label="当前密码"
                        rules={[{ required: true, message: '请输入当前密码' }]}
                      >
                        <Input.Password size="large" placeholder="验证身份" />
                      </Form.Item>
                      <Form.Item
                        name="newPassword"
                        label="新密码"
                        rules={[
                          { required: true, message: '请输入新密码' },
                          { min: 6, max: 32, message: '密码长度 6-32 位' }
                        ]}
                      >
                        <Input.Password size="large" placeholder="6-32 位" />
                      </Form.Item>
                      <Form.Item
                        name="confirmPassword"
                        label="确认新密码"
                        dependencies={['newPassword']}
                        rules={[
                          { required: true, message: '请再次输入新密码' },
                          ({ getFieldValue }) => ({
                            validator(_, value) {
                              if (!value || getFieldValue('newPassword') === value) {
                                return Promise.resolve()
                              }
                              return Promise.reject(new Error('两次输入的新密码不一致'))
                            }
                          })
                        ]}
                      >
                        <Input.Password size="large" placeholder="再次输入新密码" />
                      </Form.Item>
                      <Button type="primary" size="large" htmlType="submit" loading={saving}>
                        修改密码
                      </Button>
                      <div className="gp-section-desc" style={{ marginTop: 12 }}>
                        修改后当前登录仍然有效，下次登录需使用新密码。
                      </div>
                    </Form>
                  )
                }
              ]}
            />
          </Card>
        </Col>
      </Row>
    </div>
  )
}
