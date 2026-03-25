export const Roles = {
  Passenger: 'PASSENGER',
  Dispatcher: 'DISPATCHER',
  Admin: 'ADMIN'
} as const

export type Role = (typeof Roles)[keyof typeof Roles]
