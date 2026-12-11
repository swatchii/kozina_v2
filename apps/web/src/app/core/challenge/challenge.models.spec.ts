import { parseCentimes } from './challenge.models';
describe('money input', () => {
  it('parses dot and comma input exactly', () => {
    expect(parseCentimes('0.29')).toBe(29);
    expect(parseCentimes(' 12,5 ')).toBe(1250);
    expect(parseCentimes('100')).toBe(10000);
    expect(parseCentimes('0')).toBe(0);
  });
  it('rejects precision loss, negative, exponent and oversized input', () => {
    for (const value of ['12.345', '-1', '1e3', 'NaN', '', '1000000.01'])
      expect(parseCentimes(value)).toBeNull();
  });
});
