import { icons, IconNode } from 'lucide'

export function resolveLucideIconNode(name: string): IconNode | undefined {
  if (!name) {
    return undefined
  }
  const direct = icons[name as keyof typeof icons] as IconNode | undefined
  if (direct) {
    return direct
  }
  const pascalName = name
    .split('-')
    .filter(Boolean)
    .map((token) => token.charAt(0).toUpperCase() + token.slice(1))
    .join('')
  return icons[pascalName as keyof typeof icons] as IconNode | undefined
}
