// Turns design/tokens.json into CSS variables for the web app.
// Usage: node scripts/tokens-to-css.mjs [output file]   (default: build/tokens.css)
// Sizes in the file are unitless. Spaces, sizes, shapes and text are written in rem
// (16 = 1 rem), so they follow the browser's font setting.
import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { designDir, readJson, tokensPath } from './lib.mjs';

const kebab = (name) => name.replace(/[A-Z]/g, (letter) => `-${letter.toLowerCase()}`);
const rem = (value) => `${value / 16}rem`;

/** Returns the CSS text for the tokens. */
export function tokensToCss(tokens) {
  const colour = (theme) =>
    Object.entries(tokens.color[theme])
      .map(([role, value]) => `  --color-${kebab(role)}: ${value};`)
      .join('\n');
  const fixed = [];
  fixed.push(`  --font-latin: "${tokens.font.latin}";`);
  fixed.push(`  --font-kannada: "${tokens.font.kannada}";`);
  for (const [name, style] of Object.entries(tokens.type)) {
    const key = kebab(name);
    fixed.push(`  --type-${key}-size: ${rem(style.size)};`);
    fixed.push(`  --type-${key}-line-height: ${rem(style.lineHeight)};`);
    fixed.push(`  --type-${key}-weight: ${style.weight};`);
  }
  for (const [name, value] of Object.entries(tokens.space)) {
    fixed.push(`  --space-${kebab(name)}: ${rem(value)};`);
  }
  for (const [name, value] of Object.entries(tokens.size)) {
    fixed.push(`  --size-${kebab(name)}: ${rem(value)};`);
  }
  for (const [name, value] of Object.entries(tokens.shape)) {
    fixed.push(`  --shape-${kebab(name)}: ${value === 'full' ? '9999px' : rem(value)};`);
  }
  return [
    '/* Generated from design/tokens.json by design/scripts/tokens-to-css.mjs. Do not edit. */',
    ':root {',
    '  color-scheme: light;',
    colour('light'),
    fixed.join('\n'),
    '}',
    '',
    ':root[data-theme="dark"] {',
    '  color-scheme: dark;',
    colour('dark'),
    '}',
    '',
    '@media (prefers-color-scheme: dark) {',
    '  :root:not([data-theme="light"]) {',
    '    color-scheme: dark;',
    colour('dark').replace(/^/gm, '  '),
    '  }',
    '}',
    '',
  ].join('\n');
}

if (process.argv[1]?.endsWith('tokens-to-css.mjs')) {
  const output = resolve(process.argv[2] ?? resolve(designDir, 'build/tokens.css'));
  mkdirSync(dirname(output), { recursive: true });
  writeFileSync(output, tokensToCss(readJson(tokensPath)));
  console.log(`Wrote ${output}`);
}
