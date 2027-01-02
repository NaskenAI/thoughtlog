import js from '@eslint/js'
import prettier from 'eslint-config-prettier'
import jsxA11y from 'eslint-plugin-jsx-a11y'
import reactHooks from 'eslint-plugin-react-hooks'
import globals from 'globals'
import tseslint from 'typescript-eslint'

// The web app keeps nothing on the device (spec section 8, State). These rules
// fail the build on any use of browser storage, with or without `window.`.
const storageNames = ['localStorage', 'sessionStorage', 'indexedDB', 'caches']
const storageMessage =
  'Browser storage is not allowed in the web app (spec section 8). Keep state in memory.'

export default tseslint.config(
  { ignores: ['dist', 'coverage'] },
  js.configs.recommended,
  tseslint.configs.strict,
  reactHooks.configs.flat.recommended,
  jsxA11y.flatConfigs.recommended,
  {
    languageOptions: {
      globals: globals.browser,
    },
    rules: {
      'no-restricted-globals': [
        'error',
        ...storageNames.map((name) => ({ name, message: storageMessage })),
      ],
      'no-restricted-properties': [
        'error',
        ...['window', 'globalThis', 'self'].flatMap((object) =>
          storageNames.map((property) => ({ object, property, message: storageMessage })),
        ),
        // Any `.cookie`, so that `window.document.cookie` is caught too.
        { property: 'cookie', message: storageMessage },
      ],
    },
  },
  {
    files: ['*.config.{js,ts}'],
    languageOptions: { globals: globals.node },
  },
  // Last, so it switches off the formatting rules that Prettier owns.
  prettier,
)
