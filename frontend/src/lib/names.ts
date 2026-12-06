/** "Nguyễn Minh Anh" -> "MA": the last two words, as Vietnamese names put the given name last. */
export function initials(name = '') {
  return name
    .trim()
    .split(/\s+/)
    .slice(-2)
    .map((word) => word[0]?.toUpperCase() ?? '')
    .join('')
}
