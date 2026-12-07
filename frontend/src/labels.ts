export const statusLabel: Record<string, string> = {
  DRAFT: '草稿',
  PENDING_REVIEW: '待审核',
  PENDING_SUPPLEMENT: '待补充资料',
  PENDING_BED: '待分配床位',
  BED_RESERVED: '已预留床位',
  PENDING_NOTIFY: '待通知',
  NOTIFIED: '已通知',
  PATIENT_CONFIRMED: '患者已确认',
  ADMITTED: '已入院',
  DELAYED: '延期入院',
  OVERDUE: '超期未入院',
  CANCELLED: '已取消',
  REJECTED: '审核未通过'
}

export const bedLabel: Record<string, string> = {
  FREE: '空闲',
  OCCUPIED: '在院',
  EXPECTED_DISCHARGE: '预计出院',
  RESERVED: '已预留',
  CLEANING: '待清洁',
  DISABLED: '停用'
}

export const bedColor: Record<string, string> = {
  FREE: '#1f8a4c',
  OCCUPIED: '#1d6fbf',
  EXPECTED_DISCHARGE: '#d4a017',
  RESERVED: '#7b4db8',
  CLEANING: '#e07a2f',
  DISABLED: '#8b95a5'
}

export const priorityLabel: Record<string, string> = {
  URGENT: '紧急',
  PRIORITY: '优先',
  NORMAL: '普通',
  ELECTIVE: '择期'
}

export const supplyLabel: Record<string, string> = {
  FREE: '空闲',
  OCCUPIED: '在院占用',
  ESTIMATED_RELEASE: '预计可释放',
  RESERVED: '已预留',
  CLEANING: '待清洁（估算可安排）',
  DISABLED: '停用'
}

export function shanghaiNow(): string {
  return new Date().toLocaleString('zh-CN', { timeZone: 'Asia/Shanghai', hour12: false })
}
