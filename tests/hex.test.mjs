// Контрактные тесты фронтенда (node --test): HEX-хелперы превью.
import test from 'node:test';
import assert from 'node:assert/strict';
import { parseHex, isHex, argbToCss, hexAlpha } from '../src/core/hex.js';

test('parseHex: 6, 3 цифры, без #, пробелы, регистр', () => {
  assert.equal(parseHex('#a6c8ff'), '#A6C8FF');
  assert.equal(parseHex('a6c8ff'), '#A6C8FF');
  assert.equal(parseHex('  #abc '), '#AABBCC');
  assert.equal(parseHex('#ABC'), '#AABBCC');
});

test('parseHex: отказ на мусоре', () => {
  assert.equal(parseHex('#12'), null);
  assert.equal(parseHex('#GGGGGG'), null);
  assert.equal(parseHex(''), null);
  assert.equal(parseHex('#12345678'), null);
  assert.equal(isHex('#12345'), false);
  assert.equal(isHex('#123456'), true);
});

test('argbToCss: 8 и 6 цифр', () => {
  assert.equal(argbToCss('#FF273141'), 'rgba(39, 49, 65, 1)');
  assert.equal(argbToCss('#80273141'), 'rgba(39, 49, 65, 0.502)');
  assert.equal(argbToCss('#273141'), '#273141');
  assert.equal(argbToCss(''), 'transparent');
});

test('hexAlpha: склейка цвета и прозрачности', () => {
  assert.equal(hexAlpha('#273141', 0.82), 'rgba(39, 49, 65, 0.82)');
  assert.equal(hexAlpha('zzz', 1), 'transparent');
});
