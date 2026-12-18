export function isMobilePath(path: string): boolean {
  return path === '/m' || path.startsWith('/m/')
}
