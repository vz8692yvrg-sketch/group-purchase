import { useEffect, useMemo, useState } from 'react'

interface CountdownProps {
  /** 目标时间（后端 LocalDateTime 字符串，无时区，按浏览器本地时间解析） */
  target: string
  /** 服务端当前时间（毫秒）：用它校准本机时钟，避免倒计时和服务器判定不一致 */
  serverTime?: number
  prefix?: string
  size?: 'sm' | 'lg'
}

const pad = (n: number) => (n < 10 ? '0' + n : String(n))

/** 限时倒计时：输出 时:分:秒，到点显示「已结束」 */
export default function Countdown({ target, serverTime, prefix, size = 'sm' }: CountdownProps) {
  const targetMs = useMemo(() => new Date(target).getTime(), [target])
  // 请求带回服务器时间时，用它与本机时间的差做偏移
  const offset = useMemo(() => (serverTime ? serverTime - Date.now() : 0), [serverTime])
  const [left, setLeft] = useState(() => Math.max(0, targetMs - (Date.now() + offset)))

  useEffect(() => {
    const tick = () => setLeft(Math.max(0, targetMs - (Date.now() + offset)))
    tick()
    const timer = window.setInterval(tick, 1000)
    return () => window.clearInterval(timer)
  }, [targetMs, offset])

  const total = Math.floor(left / 1000)

  if (left <= 0) {
    return <span className={`gp-cd gp-cd-${size} gp-cd-empty`}>已结束</span>
  }

  return (
    <span className={`gp-cd gp-cd-${size}`}>
      {prefix ? <span className="gp-cd-prefix">{prefix}</span> : null}
      <i>{pad(Math.floor(total / 3600))}</i>
      <b>:</b>
      <i>{pad(Math.floor((total % 3600) / 60))}</i>
      <b>:</b>
      <i>{pad(total % 60)}</i>
    </span>
  )
}
