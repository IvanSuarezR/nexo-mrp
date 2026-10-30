// @ts-check
const eslint = require('@eslint/js');
const { defineConfig } = require('eslint/config');
const tseslint = require('typescript-eslint');
const angular = require('angular-eslint');
const importX = require('eslint-plugin-import-x');

module.exports = defineConfig([
  {
    files: ['**/*.ts'],
    plugins: {
      'import-x': importX,
    },
    extends: [
      eslint.configs.recommended,
      tseslint.configs.recommended,
      tseslint.configs.stylistic,
      angular.configs.tsRecommended,
    ],
    processor: angular.processInlineTemplates,
    settings: {
      'import-x/resolver': {
        typescript: {
          alwaysTryTypes: true,
          project: './tsconfig.json',
        },
        node: {
          extensions: ['.ts', '.d.ts', '.js'],
        },
      },
    },
    rules: {
      '@angular-eslint/directive-selector': [
        'error',
        {
          type: 'attribute',
          prefix: 'app',
          style: 'camelCase',
        },
      ],
      '@angular-eslint/component-selector': [
        'error',
        {
          type: 'element',
          prefix: 'app',
          style: 'kebab-case',
        },
      ],
      // Regla de fronteras arquitectónicas entre features
      'import-x/no-restricted-paths': [
        'error',
        {
          basePath: __dirname,
          zones: [
            {
              target: './src/app/features/administracion',
              from: './src/app/features',
              except: ['./administracion'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/catalogo',
              from: './src/app/features',
              except: ['./catalogo'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/inventario',
              from: './src/app/features',
              except: ['./inventario'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/auth',
              from: './src/app/features',
              except: ['./auth'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/perfil',
              from: './src/app/features',
              except: ['./perfil'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/mrp',
              from: './src/app/features',
              except: ['./mrp'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/compras',
              from: './src/app/features',
              except: ['./compras'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/produccion',
              from: './src/app/features',
              except: ['./produccion'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/saas',
              from: './src/app/features',
              except: ['./saas'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/features/configuracion',
              from: './src/app/features',
              except: ['./configuracion'],
              message: 'No está permitido importar entre dominios. Mueve el código compartido a shared/ o core/.',
            },
            {
              target: './src/app/core',
              from: './src/app/features',
              message: 'core/ no puede importar desde features/. Las dependencias deben fluir hacia adentro.',
            },
            {
              target: './src/app/shared',
              from: './src/app/features',
              message: 'shared/ no puede importar desde features/. Las dependencias deben fluir hacia adentro.',
            },
            // NOTA: dashboard queda exento (capa de composición).
          ],
        },
      ],
      // Reglas preexistentes degradadas a warn para no romper código preexistente
      '@typescript-eslint/no-explicit-any': 'warn',
      '@typescript-eslint/no-unused-vars': 'warn',
      '@typescript-eslint/no-empty-function': 'warn',
      '@typescript-eslint/array-type': 'warn',
      '@typescript-eslint/no-unused-expressions': 'warn',
      'prefer-const': 'warn',
      'no-useless-escape': 'warn',
      '@angular-eslint/no-output-on-prefix': 'warn',
      '@angular-eslint/no-output-native': 'warn',
      '@angular-eslint/prefer-on-push-component-change-detection': 'warn',
    },
  },
  {
    files: ['**/*.html'],
    extends: [angular.configs.templateRecommended, angular.configs.templateAccessibility],
    rules: {
      '@angular-eslint/template/label-has-associated-control': 'warn',
      '@angular-eslint/template/click-events-have-key-events': 'warn',
      '@angular-eslint/template/interactive-supports-focus': 'warn',
    },
  },
]);
