// Checks design/tokens.json against design/tokens.schema.json, plus two rules a schema cannot
// state: light and dark list the same roles in the same order (the Android build needs that),
// and every contrast pair names a role that exists.
import Ajv2020 from 'ajv/dist/2020.js';
import { readJson, schemaPath, tokensPath } from './lib.mjs';

/** Returns a list of problems; empty when the tokens are valid. */
export function validateTokens(tokens, schema) {
  const ajv = new Ajv2020({ allErrors: true, strict: true });
  const validate = ajv.compile(schema);
  const problems = [];
  if (!validate(tokens)) {
    for (const error of validate.errors) {
      const where = error.instancePath || '(the file)';
      problems.push(`${where}: ${error.message}`);
    }
  }
  const light = Object.keys(tokens?.color?.light ?? {});
  const dark = Object.keys(tokens?.color?.dark ?? {});
  if (light.join() !== dark.join()) {
    problems.push('color.light and color.dark need the same roles in the same order');
  }
  for (const [index, pair] of (tokens?.contrastPairs ?? []).entries()) {
    for (const role of pair.slice(0, 2)) {
      if (!light.includes(role)) {
        problems.push(`contrastPairs[${index}]: "${role}" is not a colour role`);
      }
    }
  }
  return problems;
}

if (process.argv[1]?.endsWith('validate.mjs')) {
  const problems = validateTokens(readJson(tokensPath), readJson(schemaPath));
  if (problems.length > 0) {
    console.error('design/tokens.json is not valid:');
    for (const problem of problems) console.error(`  - ${problem}`);
    process.exit(1);
  }
  console.log('design/tokens.json matches its schema.');
}
