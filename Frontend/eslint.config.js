// @ts-check
const eslint = require('@eslint/js');
const tseslint = require('typescript-eslint');
const angular = require('angular-eslint');

/**
 * Reglas de dependencia entre capas (ver README, "Arquitectura"):
 * - features -> core y shared; core -> shared; shared no importa de nadie.
 * - una funcionalidad nunca importa de otra.
 * - entre capas se importa con alias (@core, @shared, @features), nunca con rutas relativas.
 */
const FEATURES = [
  'auth',
  'tickets',
  'notifications',
  'dashboard',
  'administration',
  'agent',
  'home',
];

const crossLayerRelative = {
  regex: '^\\.{1,2}/(\\.\\./)*(core|shared|features)/',
  message: 'Entre capas importa con los alias @core, @shared o @features.',
};

const restrict = (...patterns) => ({
  'no-restricted-imports': ['error', { patterns: [crossLayerRelative, ...patterns] }],
});

module.exports = tseslint.config(
  {
    files: ['**/*.ts'],
    extends: [
      eslint.configs.recommended,
      ...tseslint.configs.recommended,
      ...tseslint.configs.stylistic,
      ...angular.configs.tsRecommended,
    ],
    processor: angular.processInlineTemplates,
    rules: {
      '@angular-eslint/directive-selector': [
        'error',
        { type: 'attribute', prefix: 'app', style: 'camelCase' },
      ],
      '@angular-eslint/component-selector': [
        'error',
        { type: 'element', prefix: 'app', style: 'kebab-case' },
      ],
      '@angular-eslint/prefer-on-push-component-change-detection': 'error',
      '@typescript-eslint/no-explicit-any': 'error',
      ...restrict(),
    },
  },
  {
    files: ['src/app/shared/**/*.ts'],
    rules: restrict({
      regex: '^@(core|features)/',
      message: 'shared no puede depender de core ni de features.',
    }),
  },
  {
    files: ['src/app/core/**/*.ts'],
    rules: restrict({ regex: '^@features/', message: 'core no puede depender de features.' }),
  },
  ...FEATURES.map((name) => ({
    files: [`src/app/features/${name}/**/*.ts`],
    rules: restrict({
      regex: `^@features/(?!${name}/)`,
      message: 'Una funcionalidad no importa de otra: sube lo común a shared.',
    }),
  })),
  {
    files: ['**/*.html'],
    extends: [...angular.configs.templateRecommended, ...angular.configs.templateAccessibility],
    rules: {},
  },
);
