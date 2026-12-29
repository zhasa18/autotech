import { describe, expect, it } from 'vitest';
import { formatDate, formatMoney, parseAmount, previewLineTotalCents } from './money';

describe('formatMoney', () => {
	it('formats cents as dollars with thousands separators', () => {
		expect(formatMoney(0)).toBe('$0.00');
		expect(formatMoney(4550)).toBe('$45.50');
		expect(formatMoney(123456789)).toBe('$1,234,567.89');
	});

	it('puts the minus sign before the dollar sign', () => {
		expect(formatMoney(-2000)).toBe('-$20.00');
	});
});

describe('formatDate', () => {
	it('formats an ISO date without shifting the day', () => {
		expect(formatDate('2026-03-10')).toBe('Mar 10, 2026');
	});
});

describe('parseAmount', () => {
	it('reads plain numbers and rejects anything else', () => {
		expect(parseAmount(' 45.50 ')).toBe(45.5);
		expect(parseAmount('')).toBeNull();
		expect(parseAmount('abc')).toBeNull();
		expect(parseAmount('1e5')).toBeNull();
	});
});

describe('previewLineTotalCents', () => {
	it('multiplies quantity by unit price in cents', () => {
		expect(previewLineTotalCents('2', '45.50')).toBe(9100);
		expect(previewLineTotalCents('1.5', '85.33')).toBe(12800);
	});

	it('uses the price as the whole amount of a flat line', () => {
		expect(previewLineTotalCents('', '427', true)).toBe(42700);
		expect(previewLineTotalCents('3', '427.00', true)).toBe(42700);
		expect(previewLineTotalCents('1', '', true)).toBeNull();
	});

	it('is null while either value is not a number yet', () => {
		expect(previewLineTotalCents('', '10')).toBeNull();
		expect(previewLineTotalCents('1', 'abc')).toBeNull();
	});
});
