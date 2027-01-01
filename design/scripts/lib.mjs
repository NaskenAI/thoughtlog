// Shared helpers for the design token scripts. No dependencies.
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, resolve } from 'node:path';

const here = dirname(fileURLToPath(import.meta.url));

/** The design/ folder. */
export const designDir = resolve(here, '..');

/** Reads and parses a JSON file; the path defaults are inside design/. */
export function readJson(path) {
  return JSON.parse(readFileSync(path, 'utf8'));
}

export const tokensPath = resolve(designDir, 'tokens.json');
export const schemaPath = resolve(designDir, 'tokens.schema.json');

/** Minimum contrast by kind (design doc section 15). */
export const MINIMUM = { text: 4.5, icon: 3, border: 3 };

function channel(value) {
  const c = value / 255;
  return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
}

/** WCAG 2.1 relative luminance of a #RRGGBB colour. */
export function luminance(hex) {
  const r = parseInt(hex.slice(1, 3), 16);
  const g = parseInt(hex.slice(3, 5), 16);
  const b = parseInt(hex.slice(5, 7), 16);
  return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b);
}

/** WCAG 2.1 contrast ratio between two #RRGGBB colours. */
export function contrast(a, b) {
  const la = luminance(a);
  const lb = luminance(b);
  const [light, dark] = la >= lb ? [la, lb] : [lb, la];
  return (light + 0.05) / (dark + 0.05);
}
