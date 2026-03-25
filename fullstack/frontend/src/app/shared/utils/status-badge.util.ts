export function statusBadgeClass(status: string): string {
  const value = status.toUpperCase()
  if (value === 'APPROVED' || value === 'READ' || value === 'SUCCESS') {
    return 'status-badge status-approved'
  }
  if (value === 'PENDING' || value === 'RESERVED' || value === 'UNREAD') {
    return 'status-badge status-pending'
  }
  if (value === 'UNDER_REVIEW' || value === 'IN_REVIEW') {
    return 'status-badge status-under-review'
  }
  if (value === 'RETURNED') {
    return 'status-badge status-returned'
  }
  return 'status-badge status-rejected'
}
