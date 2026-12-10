// 用系统 Edge + puppeteer-core 截取关键页面（用于项目报告与演示材料）
const puppeteer = require('puppeteer-core')
const path = require('path')

const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'
const OUT = process.argv[2] || '.'
const BASE = 'http://127.0.0.1:5173'

async function loginAs(page, username) {
  await page.goto(BASE + '/login', { waitUntil: 'networkidle2' })
  await page.evaluate(async (u) => {
    const r = await fetch('/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: u, password: '123456' })
    })
    const j = await r.json()
    localStorage.setItem('gp_token', j.data.accessToken)
    localStorage.setItem('gp_user', JSON.stringify(j.data))
  }, username)
}

// tabText：传入后先点击该文字的页签再截图
async function shot(page, url, name, tabText) {
  await page.goto(BASE + url, { waitUntil: 'networkidle2' })
  await new Promise((r) => setTimeout(r, 1200))
  if (tabText) {
    await page.evaluate((t) => {
      const el = [...document.querySelectorAll('.ant-tabs-tab')].find((n) => n.textContent.trim() === t)
      el.querySelector('.ant-tabs-tab-btn').click()
    }, tabText)
    await new Promise((r) => setTimeout(r, 900))
  }
  await page.screenshot({ path: path.join(OUT, name) })
  console.log('shot', name)
}

;(async () => {
  const browser = await puppeteer.launch({
    executablePath: EDGE,
    headless: 'new',
    args: ['--no-sandbox', '--disable-gpu']
  })
  const page = await browser.newPage()
  await page.setViewport({ width: 1440, height: 900 })

  await shot(page, '/login', 'ui_1_login.png')

  await loginAs(page, 'user03')
  await shot(page, '/activities', 'ui_2_activities.png')
  await shot(page, '/activities/3', 'ui_3_detail.png')
  await shot(page, '/orders', 'ui_4_orders.png')

  await loginAs(page, 'leader01')
  await shot(page, '/leader', 'ui_5_leader.png')

  await loginAs(page, 'admin')
  await shot(page, '/admin', 'ui_6_admin.png', '团购管理')

  await browser.close()
})().catch((e) => { console.error(e); process.exit(1) })
