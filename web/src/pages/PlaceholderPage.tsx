type PlaceholderPageProps = {
  heading: string
}

/**
 * Stands in for a page until its task builds it (D1 to D4). It shows the page's
 * heading, so the routes and the heading order can be tested now.
 */
export function PlaceholderPage({ heading }: PlaceholderPageProps) {
  return (
    <>
      <h1>{heading}</h1>
      <p>This page is not built yet.</p>
    </>
  )
}
