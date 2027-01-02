import { QueryClientProvider, type QueryClient } from '@tanstack/react-query'
import { RouterProvider } from 'react-router'
import type { createBrowserRouter } from 'react-router'

type AppProps = {
  router: ReturnType<typeof createBrowserRouter>
  queryClient: QueryClient
}

/**
 * The app's providers. The router and the query client are passed in, so a test
 * can give it a memory router and a fresh cache.
 */
export function App({ router, queryClient }: AppProps) {
  return (
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  )
}
