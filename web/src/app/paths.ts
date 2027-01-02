/**
 * The paths of the pages in design doc section 12, as proposed in web/README.md.
 * The patient and share IDs are opaque; whether IDs may appear in paths at all is
 * open point 4 in that file.
 */
export const paths = {
  signIn: '/sign-in',
  patients: '/patients',
  patient: '/patients/:patientId',
  summary: '/patients/:patientId/summaries/:shareId',
  invites: '/invites',
  account: '/account',
} as const
