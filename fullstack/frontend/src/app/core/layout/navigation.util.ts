export interface NavItem {
  label: string
  to: string
  icon: string
}

export const PASSENGER_NAV: NavItem[] = [
  { label: 'Dashboard', to: '/passenger/dashboard', icon: 'layout-dashboard' },
  { label: 'Search', to: '/passenger/search', icon: 'search' },
  { label: 'My Reservations', to: '/passenger/reservations', icon: 'calendar-check-2' },
  { label: 'Preferences', to: '/passenger/preferences', icon: 'settings-2' },
  { label: 'Messages', to: '/passenger/messages', icon: 'mail' }
]

export const DISPATCHER_NAV: NavItem[] = [
  { label: 'Dashboard', to: '/dispatcher/dashboard', icon: 'layout-dashboard' },
  { label: 'Tasks', to: '/dispatcher/tasks', icon: 'list-checks' },
  { label: 'Workflow', to: '/dispatcher/workflow', icon: 'workflow' }
]

export const ADMIN_NAV: NavItem[] = [
  { label: 'Dashboard', to: '/admin/dashboard', icon: 'layout-dashboard' },
  { label: 'Templates', to: '/admin/templates', icon: 'files' },
  { label: 'Sorting Weights', to: '/admin/weights', icon: 'sliders-horizontal' },
  { label: 'Dictionaries', to: '/admin/dictionaries', icon: 'book-a' },
  { label: 'Integration', to: '/admin/integration', icon: 'database-backup' }
]

export const PAGE_TITLE_MAP: Record<string, string> = {
  '/passenger/dashboard': 'Passenger Dashboard',
  '/passenger/search': 'Route Search',
  '/passenger/reservations': 'My Reservations',
  '/passenger/preferences': 'Notification Preferences',
  '/passenger/messages': 'Message Center',
  '/dispatcher/dashboard': 'Dispatcher Dashboard',
  '/dispatcher/tasks': 'Task Management',
  '/dispatcher/workflow': 'Workflow Tracking',
  '/admin/dashboard': 'Admin Dashboard',
  '/admin/templates': 'Template Management',
  '/admin/weights': 'Sorting Weights',
  '/admin/dictionaries': 'Dictionary Management',
  '/admin/integration': 'Integration Control'
}

export function navForRole(role: string): NavItem[] {
  if (role === 'PASSENGER') {
    return PASSENGER_NAV
  }
  if (role === 'DISPATCHER') {
    return DISPATCHER_NAV
  }
  if (role === 'ADMIN') {
    return ADMIN_NAV
  }
  return []
}

export function pageTitleForUrl(url: string): string {
  return PAGE_TITLE_MAP[url] ?? 'BusNexus'
}
