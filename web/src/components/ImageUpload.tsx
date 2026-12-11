import { useState } from 'react'
import { Upload, message } from 'antd'
import { LoadingOutlined, PlusOutlined } from '@ant-design/icons'
import { upload } from '../api'

interface Props {
  /** 受控值：图片地址，由 Form.Item 注入 */
  value?: string
  onChange?: (url: string) => void
  /** 预览区边长（px） */
  size?: number
  shape?: 'square' | 'circle'
  /** 占位文案，如「上传封面」 */
  placeholder?: string
}

/**
 * 单图上传：上传成功后把后端返回的 /uploads/xxx 地址抛给表单
 * 选图即上传（受控组件），不做本地对象 URL，避免刷新后失效
 */
export default function ImageUpload({
  value,
  onChange,
  size = 104,
  shape = 'square',
  placeholder = '上传图片'
}: Props) {
  const [loading, setLoading] = useState(false)

  const beforeUpload = async (file: File) => {
    if (!file.type.startsWith('image/')) {
      message.error('请选择图片文件')
      return Upload.LIST_IGNORE
    }
    if (file.size > 5 * 1024 * 1024) {
      message.error('图片不能超过 5MB')
      return Upload.LIST_IGNORE
    }
    setLoading(true)
    try {
      const url = await upload(file)
      onChange?.(url)
    } catch {
      // 错误提示已由 axios 拦截器统一弹出
    } finally {
      setLoading(false)
    }
    // 阻止 antd 自己的上传行为：图片已经由 upload() 提交
    return Upload.LIST_IGNORE
  }

  return (
    <div className="gp-uploader" style={{ width: size }}>
      <Upload
        accept="image/*"
        showUploadList={false}
        maxCount={1}
        beforeUpload={beforeUpload}
      >
        <div
          className={'gp-uploader-box' + (shape === 'circle' ? ' circle' : '')}
          style={{ width: size, height: size }}
        >
          {value ? (
            <img src={value} alt="已上传" className="gp-uploader-img" />
          ) : (
            <div className="gp-uploader-empty">
              {loading ? <LoadingOutlined /> : <PlusOutlined />}
              <span>{placeholder}</span>
            </div>
          )}
          {value && loading && (
            <div className="gp-uploader-mask"><LoadingOutlined /></div>
          )}
        </div>
      </Upload>
      {value && (
        <button
          type="button"
          className="gp-uploader-clear"
          onClick={() => onChange?.('')}
        >
          移除
        </button>
      )}
    </div>
  )
}
