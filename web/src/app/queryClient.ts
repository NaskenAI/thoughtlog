import { QueryClient } from '@tanstack/react-query'

/**
 * The cache for server state. It lives in memory only (spec section 8): no
 * persister is attached, so a page reload starts with an empty cache.
 */
export function createQueryClient(): QueryClient {
  return new QueryClient()
}
