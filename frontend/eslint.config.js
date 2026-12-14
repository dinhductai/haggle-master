import js from '@eslint/js';
import globals from 'globals';
import tseslint from 'typescript-eslint';

export default tseslint.config(
  { ignores: ['dist/', 'coverage/'] },
  js.configs.recommended,
  ...tseslint.configs.recommended,
  {
    files: ['**/*.{ts,js}'],
    languageOptions: {
      ecmaVersion: 2022,
      sourceType: 'module',
      globals: globals.browser,
    },
    rules: {
      // Game rules live on the server; never fall back to Math.random for anything gameplay-related.
      'no-restricted-properties': [
        'error',
        { object: 'Math', property: 'random', message: 'Randomness is server-side (ADR-08).' },
      ],
      eqeqeq: ['error', 'always'],
    },
  },
);
