// Reads the contrastPairs in design/tokens.json and fails when a pairing is below the minimum
// in either theme: 4.5:1 for text, 3:1 for icons and borders (design doc section 15).
import { MINIMUM, contrast, readJson, tokensPath } from './lib.mjs';

/** Returns one result for each pair and theme. */
export function checkContrast(tokens) {
  const results = [];
  for (const theme of ['light', 'dark']) {
    const colours = tokens.color[theme];
    for (const [foreground, background, kind] of tokens.contrastPairs) {
      const ratio = contrast(colours[foreground], colours[background]);
      results.push({ theme, foreground, background, kind, ratio, minimum: MINIMUM[kind],
        passes: ratio >= MINIMUM[kind] });
    }
  }
  return results;
}

if (process.argv[1]?.endsWith('check-contrast.mjs')) {
  const results = checkContrast(readJson(tokensPath));
  const failures = results.filter((result) => !result.passes);
  for (const r of failures) {
    console.error(`${r.theme}: ${r.foreground} on ${r.background} (${r.kind}) is ` +
      `${r.ratio.toFixed(2)}:1, needs ${r.minimum}:1`);
  }
  if (failures.length > 0) {
    console.error(`${failures.length} of ${results.length} pairings fail.`);
    process.exit(1);
  }
  console.log(`All ${results.length} pairings pass (both themes).`);
}
