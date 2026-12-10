import { useState, type ReactNode } from 'react'
import type { ActivityVO } from '../types'

/**
 * 取商品封面地址：优先用后端返回的 coverImg（product.cover_img），
 * 没有返回时按商品 id 兜底到 public/img/{productId}.jpg。
 */
export function coverUrlOf(a: Pick<ActivityVO, 'coverImg' | 'productId'>): string {
  return a.coverImg || `/img/${a.productId}.jpg`
}

interface CoverImageProps {
  src: string
  alt: string
  className: string
  /** 图片不存在或加载失败时显示的占位内容 */
  fallback: ReactNode
}

/** 商品封面图：加载失败自动回退到占位内容，避免页面出现破图 */
export default function CoverImage({ src, alt, className, fallback }: CoverImageProps) {
  const [failed, setFailed] = useState(false)
  if (failed) return <>{fallback}</>
  return (
    <img
      className={className}
      src={src}
      alt={alt}
      loading="lazy"
      onError={() => setFailed(true)}
    />
  )
}
