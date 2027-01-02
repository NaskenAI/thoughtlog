import { NavLink, Outlet } from 'react-router'
import { paths } from './paths'

/** The frame around every page: a header with the main navigation, and the page. */
export function Layout() {
  return (
    <>
      <header>
        <nav aria-label="Main">
          <ul>
            <li>
              <NavLink to={paths.patients}>Patients</NavLink>
            </li>
            <li>
              <NavLink to={paths.invites}>Invites</NavLink>
            </li>
            <li>
              <NavLink to={paths.account}>Account</NavLink>
            </li>
          </ul>
        </nav>
      </header>
      <main>
        <Outlet />
      </main>
    </>
  )
}
