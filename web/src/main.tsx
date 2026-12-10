import React from 'react'
import ReactDOM from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import { ConfigProvider, App as AntApp } from 'antd'
import zhCN from 'antd/locale/zh_CN'
import 'antd/dist/reset.css'
import './style.css'
import App from './App'

const theme = {
  token: {
    colorPrimary: '#ff6b35',
    colorInfo: '#ff6b35',
    colorSuccess: '#16b364',
    colorWarning: '#f59e0b',
    colorError: '#ef4444',
    colorTextBase: '#21303f',
    colorBgLayout: '#f7f9fc',
    borderRadius: 10,
    controlHeight: 38,
    fontFamily:
      "-apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Hiragino Sans GB', 'Microsoft YaHei', sans-serif"
  },
  components: {
    Button: { borderRadius: 10, primaryShadow: '0 6px 16px rgba(255, 107, 53, 0.28)' },
    Card: { borderRadiusLG: 20 },
    Input: { borderRadius: 10 },
    InputNumber: { borderRadius: 10 },
    Select: { borderRadius: 10 },
    Table: {
      headerBg: '#f8fafc',
      headerColor: '#6b7a8c',
      headerSplitColor: 'transparent',
      rowHoverBg: '#fffaf7',
      borderRadius: 14
    },
    Tag: { borderRadiusSM: 8 },
    Tabs: { itemSelectedColor: '#f04e23', inkBarColor: '#ff6b35' },
    Pagination: { itemActiveBg: '#fff1ea' }
  }
}

ReactDOM.createRoot(document.getElementById('root') as HTMLElement).render(
  <React.StrictMode>
    <ConfigProvider locale={zhCN} theme={theme}>
      <AntApp>
        <BrowserRouter>
          <App />
        </BrowserRouter>
      </AntApp>
    </ConfigProvider>
  </React.StrictMode>
)
