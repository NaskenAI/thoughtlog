import assert from 'node:assert/strict';
import { test } from 'node:test';
import { checkContrast } from './check-contrast.mjs';
import { MINIMUM, contrast, readJson, schemaPath, tokensPath } from './lib.mjs';
import { tokensToCss } from './tokens-to-css.mjs';
import { validateTokens } from './validate.mjs';

const schema = readJson(schemaPath);
const fresh = () => structuredClone(readJson(tokensPath));

test('the committed tokens match the schema', () => {
  assert.deepEqual(validateTokens(fresh(), schema), []);
});

test('a colour that is not #RRGGBB is refused', () => {
  const tokens = fresh();
  tokens.color.light.primary = '#1F6F7';
  assert.match(validateTokens(tokens, schema).join('\n'), /primary/);
});

test('a decimal size is refused', () => {
  const tokens = fresh();
  tokens.space.m = 16.5;
  assert.match(validateTokens(tokens, schema).join('\n'), /space\/m/);
});

test('a missing colour role is refused', () => {
  const tokens = fresh();
  delete tokens.color.dark.help;
  assert.notEqual(validateTokens(tokens, schema).length, 0);
});

test('light and dark in a different order are refused', () => {
  const tokens = fresh();
  const { primary, onPrimary, ...rest } = tokens.color.dark;
  tokens.color.dark = { onPrimary, primary, ...rest };
  assert.match(validateTokens(tokens, schema).join('\n'), /same order/);
});

test('a contrast pair with an unknown role is refused', () => {
  const tokens = fresh();
  tokens.contrastPairs.push(['onSurface', 'nowhere', 'text']);
  assert.notEqual(validateTokens(tokens, schema).length, 0);
});

test('the contrast ratio of black on white is 21:1', () => {
  assert.equal(Math.round(contrast('#000000', '#FFFFFF')), 21);
});

test('every committed pairing passes in both themes', () => {
  const results = checkContrast(fresh());
  assert.equal(results.length, fresh().contrastPairs.length * 2);
  assert.deepEqual(results.filter((result) => !result.passes), []);
});

test('a text pairing below 4.5:1 fails', () => {
  const tokens = fresh();
  tokens.color.light.onSurface = '#9A9A9A';
  const failures = checkContrast(tokens).filter((result) => !result.passes);
  assert.ok(failures.some((f) => f.foreground === 'onSurface' && f.kind === 'text'));
});

test('icons and borders need 3:1, text needs 4.5:1', () => {
  assert.deepEqual(MINIMUM, { text: 4.5, icon: 3, border: 3 });
});

test('the CSS has one variable for each token', () => {
  const tokens = fresh();
  const css = tokensToCss(tokens);
  assert.match(css, /--color-primary: #1F6F78;/);
  assert.match(css, /--color-on-surface-variant:/);
  assert.match(css, /--space-card-gap: 0\.75rem;/);
  assert.match(css, /--shape-button: 9999px;/);
  assert.match(css, /--type-title-large-size: 1\.375rem;/);
  const roles = Object.keys(tokens.color.light).length;
  for (const theme of ['light', 'dark']) {
    const value = tokens.color[theme].surface;
    assert.ok(css.includes(value), `${theme} surface ${value} is in the CSS`);
  }
  assert.equal((css.match(/--color-/g) ?? []).length, roles * 3);
});

test('dark colours apply by choice and by the phone setting', () => {
  const css = tokensToCss(fresh());
  assert.match(css, /:root\[data-theme="dark"\]/);
  assert.match(css, /prefers-color-scheme: dark/);
});
