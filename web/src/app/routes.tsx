import { Navigate, type RouteObject } from 'react-router'
import { PlaceholderPage } from '../pages/PlaceholderPage'
import { Layout } from './Layout'
import { paths } from './paths'

/**
 * One route per page of design doc section 12. Every page is a placeholder in
 * this task (C1). Sign-in has no navigation around it. Nothing checks for a
 * signed-in therapist yet: that comes with the sign-in task (D2).
 */
export const routes: RouteObject[] = [
  { path: paths.signIn, element: <PlaceholderPage heading="Sign in" /> },
  {
    element: <Layout />,
    children: [
      { path: '/', element: <Navigate to={paths.patients} replace /> },
      { path: paths.patients, element: <PlaceholderPage heading="Patients" /> },
      { path: paths.patient, element: <PlaceholderPage heading="Patient" /> },
      { path: paths.summary, element: <PlaceholderPage heading="Summary" /> },
      { path: paths.invites, element: <PlaceholderPage heading="Invites" /> },
      { path: paths.account, element: <PlaceholderPage heading="Account" /> },
      { path: '*', element: <PlaceholderPage heading="Page not found" /> },
    ],
  },
]
