import type { IconName } from '../components/Icon'

const toolIcons: IconName[] = ['wheel', 'users', 'timer', 'volume', 'seat', 'dice', 'qr', 'link', 'embed', 'tools']

/** The admin types an icon name; one this app does not draw falls back to the generic tools icon. */
export function toolIcon(name: string): IconName {
  return (toolIcons as string[]).includes(name) ? (name as IconName) : 'tools'
}

export const pickableToolIcons = toolIcons
