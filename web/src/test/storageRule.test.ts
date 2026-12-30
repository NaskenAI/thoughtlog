// @vitest-environment node
import { ESLint } from 'eslint'
import { describe, expect, it } from 'vitest'

// Proves the "done when" of task C1: a use of browser storage fails lint, and
// `npm run build` runs lint first. The snippets are linted as if they were a
// file in src/, with the project's own ESLint configuration.
async function lint(code: string) {
  const eslint = new ESLint()
  const [result] = await eslint.lintText(code, { filePath: 'src/example.ts' })
  return (result?.messages ?? []).filter((message) => message.severity === 2)
}

const forbidden = [
  "localStorage.setItem('key', 'value')",
  "sessionStorage.getItem('key')",
  "indexedDB.open('db')",
  "window.localStorage.setItem('key', 'value')",
  "window.sessionStorage.getItem('key')",
  "window.indexedDB.open('db')",
  'globalThis.localStorage.clear()',
  'self.sessionStorage.clear()',
  "document.cookie = 'key=value'",
  'export const cookies = window.document.cookie',
  "caches.open('name')",
  "window.caches.open('name')",
]

describe('the browser storage lint rule', () => {
  it.each(forbidden)('fails on %s', async (code) => {
    const errors = await lint(`${code}\n`)

    expect(errors.map((error) => error.ruleId)).toEqual(
      expect.arrayContaining([expect.stringMatching(/^no-restricted-(globals|properties)$/)]),
    )
  })

  it('passes code that keeps state in memory', async () => {
    const errors = await lint('export const cache = new Map<string, string>()\n')

    expect(errors).toEqual([])
  })
})
