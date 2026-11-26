import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import Ajv2020 from 'ajv/dist/2020';
import { parse } from 'yaml';
import { CRAVING_MAX_LENGTH } from './recipe.models';

interface ManifestEntry {
  file: string;
  schema: string;
  valid: boolean;
  violatedRule: string | null;
}

// `ng test` runs from frontend/: the contract lives next to it and is read in place.
const CONTRACT_DIR = resolve(process.cwd(), '..', 'contract');
const EXAMPLES_DIR = join(CONTRACT_DIR, 'examples');
const EXCHANGES = ['Pantry', 'GenerateRecipesRequest', 'GenerateRecipesResponse', 'ApiError'];

const manifest: ManifestEntry[] = JSON.parse(readFileSync(join(EXAMPLES_DIR, 'manifest.json'), 'utf8'));
const openApi = parse(readFileSync(join(CONTRACT_DIR, 'openapi.yaml'), 'utf8'));

// Unknown extra fields are tolerated: no strict additionalProperties, and strict mode off
// so that OpenAPI-only keywords (description, example...) do not break compilation.
const ajv = new Ajv2020({ strict: false, allErrors: true });
ajv.addSchema({ $id: 'contract', components: openApi.components }, 'contract');

function isValid(entry: ManifestEntry): boolean {
  let payload: unknown;
  try {
    payload = JSON.parse(readFileSync(join(EXAMPLES_DIR, entry.file), 'utf8'));
  } catch {
    return false; // not JSON at all
  }
  const validate = ajv.getSchema(`contract#/components/schemas/${entry.schema}`);
  if (!validate) {
    throw new Error(`Unknown schema in manifest: ${entry.schema}`);
  }
  return validate(payload) as boolean;
}

function listFiles(folder: 'valid' | 'invalid'): string[] {
  return readdirSync(join(EXAMPLES_DIR, folder)).map((name) => `${folder}/${name}`);
}

describe('API contract examples', () => {
  describe('conformance to openapi.yaml', () => {
    manifest.forEach((entry) => {
      it(`${entry.file} is ${entry.valid ? 'valid' : 'invalid'} against ${entry.schema}`, () => {
        expect(isValid(entry)).toBe(entry.valid);
        if (!entry.valid) {
          expect(typeof entry.violatedRule).toBe('string');
          expect((entry.violatedRule ?? '').trim()).not.toBe('');
        }
      });
    });
  });

  describe('completeness', () => {
    EXCHANGES.forEach((schema) => {
      it(`has at least one valid example for ${schema}`, () => {
        expect(manifest.filter((e) => e.schema === schema && e.valid).length).toBeGreaterThanOrEqual(1);
      });
    });

    it('has at least 8 invalid examples', () => {
      expect(manifest.filter((e) => !e.valid).length).toBeGreaterThanOrEqual(8);
    });

    it('documents a violated rule for every invalid example', () => {
      const blank = manifest.filter((e) => !e.valid && !(e.violatedRule ?? '').trim());
      expect(blank.map((e) => e.file)).toEqual([]);
    });

    it('lists every example file of valid/ and invalid/ in the manifest', () => {
      const listed = new Set(manifest.map((e) => e.file));
      const missing = [...listFiles('valid'), ...listFiles('invalid')].filter((f) => !listed.has(f));
      expect(missing).toEqual([]);
    });

    it('only lists files that exist', () => {
      const absent = manifest.filter((e) => !existsSync(join(EXAMPLES_DIR, e.file)));
      expect(absent.map((e) => e.file)).toEqual([]);
    });
  });

  describe('craving limit', () => {
    it('CRAVING_MAX_LENGTH equals the maxLength of GenerateRecipesRequest.craving', () => {
      const maxLength = openApi.components.schemas.GenerateRecipesRequest.properties.craving.maxLength;
      expect(CRAVING_MAX_LENGTH).toBe(maxLength);
    });
  });
});
