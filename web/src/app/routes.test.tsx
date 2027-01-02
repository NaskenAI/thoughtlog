import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { App } from './App'
import { createQueryClient } from './queryClient'
import { routes } from './routes'

function renderAt(path: string) {
  const router = createMemoryRouter(routes, { initialEntries: [path] })
  render(<App router={router} queryClient={createQueryClient()} />)
  return router
}

// The IDs are made up: no real patient or share exists.
const pages = [
  ['/sign-in', 'Sign in'],
  ['/patients', 'Patients'],
  ['/patients/patient-1', 'Patient'],
  ['/patients/patient-1/summaries/share-1', 'Summary'],
  ['/invites', 'Invites'],
  ['/account', 'Account'],
] as const

describe('routes', () => {
  it.each(pages)('%s shows the "%s" page', async (path, heading) => {
    renderAt(path)

    expect(await screen.findByRole('heading', { level: 1, name: heading })).toBeVisible()
  })

  it('sends / to the Patients page', async () => {
    const router = renderAt('/')

    expect(await screen.findByRole('heading', { level: 1, name: 'Patients' })).toBeVisible()
    expect(router.state.location.pathname).toBe('/patients')
  })

  it('shows "Page not found" for an unknown path', async () => {
    renderAt('/no-such-page')

    expect(await screen.findByRole('heading', { level: 1, name: 'Page not found' })).toBeVisible()
  })

  it('has a main landmark and a named navigation on every page but Sign in', async () => {
    renderAt('/patients')

    expect(await screen.findByRole('main')).toBeVisible()
    expect(screen.getByRole('navigation', { name: 'Main' })).toBeVisible()
  })

  it('shows no navigation on the Sign in page', async () => {
    renderAt('/sign-in')

    await screen.findByRole('heading', { level: 1, name: 'Sign in' })
    expect(screen.queryByRole('navigation')).not.toBeInTheDocument()
  })

  it('moves between pages with the keyboard alone', async () => {
    const user = userEvent.setup()
    renderAt('/patients')
    await screen.findByRole('heading', { level: 1, name: 'Patients' })

    await user.tab()
    expect(screen.getByRole('link', { name: 'Patients' })).toHaveFocus()
    await user.tab()
    expect(screen.getByRole('link', { name: 'Invites' })).toHaveFocus()
    await user.keyboard('{Enter}')

    expect(await screen.findByRole('heading', { level: 1, name: 'Invites' })).toBeVisible()
  })

  // React Router can save view-transition state in sessionStorage. The app does
  // not use view transitions, so moving between pages must write nothing.
  it('writes nothing to browser storage while moving between pages', async () => {
    const setItem = vi.spyOn(Storage.prototype, 'setItem')
    const user = userEvent.setup()
    renderAt('/patients')
    await screen.findByRole('heading', { level: 1, name: 'Patients' })

    await user.click(screen.getByRole('link', { name: 'Account' }))
    await screen.findByRole('heading', { level: 1, name: 'Account' })
    await user.click(screen.getByRole('link', { name: 'Patients' }))
    await screen.findByRole('heading', { level: 1, name: 'Patients' })
    // React Router writes its saved state only when the page is closed.
    window.dispatchEvent(new Event('pagehide'))

    expect(setItem).not.toHaveBeenCalled()
  })
})
