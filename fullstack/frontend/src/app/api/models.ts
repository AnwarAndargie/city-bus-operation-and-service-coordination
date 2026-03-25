export interface ApiValidationError {
  field: string
  message: string
}

export interface ApiResponse<T> {
  success: boolean
  message: string
  data: T
  errorCode?: string
  errors?: ApiValidationError[]
  timestamp: string
  traceId: string
}

export interface PageResponse<T> {
  items: T[]
  page: number
  size: number
  total: number
  totalPages: number
}

export interface LoginRequest {
  username: string
  password: string
}

export interface LoginResponse {
  token: string
  expiresAt: string
  user: {
    id: number
    username: string
    roles: string[]
  }
}

export interface SearchSuggestion {
  type: string
  id: number
  display: string
  matchedBy: string
}

export interface SearchResultItem {
  stopId: number
  stopName: string
  routeNumbers: string[]
  frequencyPriority: number
  stopPopularity: number
  finalScore: number
}

export interface NotificationPreference {
  enabled: boolean
  dndEnabled: boolean
  dndStart: string
  dndEnd: string
  remindBeforeMinutes: number
}

export interface ReservationItem {
  id: number
  stopId: number
  stopName: string
  routeNumber: string
  scheduledStartTime: string
  status: string
  createdAt: string
}

export interface ReservationCreateRequest {
  stopId: number
  routeNumber: string
  scheduledStartTime: string
}

export interface MessageItem {
  id: number
  title: string
  content: string
  sensitivityLevel: string
  status: string
  eventType: string
  createdAt: string
  readAt: string | null
}

export interface TaskItem {
  id: number
  category: string
  status: string
  title: string
  submittedAt: string
  updatedAt: string
}

export interface WorkflowTransition {
  id: number
  fromState: string
  toState: string
  action: string
  comment: string
  createdAt: string
}

export interface TaskDetail {
  id: number
  category: string
  status: string
  title: string
  payloadJson: string
  submittedAt: string
  updatedAt: string
  deadlineAt: string
  workflowInstanceId: number
  workflowStatus: string
  history: WorkflowTransition[]
}

export interface Template {
  id: number
  code: string
  title: string
  body: string
  sensitivityLevel: string
  enabled: boolean
}

export interface SortingWeight {
  id: number
  frequencyPriorityWeight: number
  stopPopularityWeight: number
  versionComment: string
  active: boolean
}

export interface DictionaryItem {
  id: number
  dictionaryType: string
  dictionaryKey: string
  dictionaryValue: string
  enabled: boolean
}

export interface IntegrationJob {
  id: number
  sourceType: string
  status: string
  errorMessage: string | null
  changesDetected: boolean
  abnormalCleaningDetected: boolean
  dispatcherTaskIds: number[]
  createdAt: string
  updatedAt: string
}
