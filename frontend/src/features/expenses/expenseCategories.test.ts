import { describe, expect, it } from 'vitest';
import {
  EXPENSE_CATEGORY_CATALOG,
  formatExpenseSubtypeLabel,
  formatPaymentMethodLabel,
  getExpenseCategoryDefinition,
} from './expenseCategories';

describe('expenseCategories catalog', () => {
  it('defines all 18 contextual expense categories with unique subtypes', () => {
    expect(EXPENSE_CATEGORY_CATALOG).toHaveLength(18);
    const subtypes = new Set(EXPENSE_CATEGORY_CATALOG.map((item) => item.subtype));
    expect(subtypes.size).toBe(18);
  });

  it('routes module-backed categories to their authoritative modules to prevent duplicates', () => {
    expect(getExpenseCategoryDefinition('FUEL').routingTarget).toBe('FUEL');
    expect(getExpenseCategoryDefinition('PUC_CERTIFICATE').routingTarget).toBe('PUC');
    expect(getExpenseCategoryDefinition('INSURANCE_PREMIUM').routingTarget).toBe('INSURANCE');
    expect(getExpenseCategoryDefinition('LOCAL_MECHANIC_REPAIR').routingTarget).toBe('MAINTENANCE');
    expect(getExpenseCategoryDefinition('TYRES_PUNCTURE').routingTarget).toBe('MAINTENANCE');
    expect(getExpenseCategoryDefinition('BATTERY_REPLACEMENT').routingTarget).toBe('MAINTENANCE');
    expect(getExpenseCategoryDefinition('OIL_LUBRICANTS').routingTarget).toBe('MAINTENANCE');
    expect(getExpenseCategoryDefinition('GENERAL_MAINTENANCE').routingTarget).toBe('MAINTENANCE');
  });

  it('routes standalone categories directly to the unified expense ledger', () => {
    const standalone = [
      'FASTAG_TOLL',
      'TOWING',
      'PARKING',
      'WASHING_DETAILING',
      'SPARE_PARTS',
      'ACCESSORIES',
      'ROADSIDE_ASSISTANCE',
      'ROAD_TAX_REGISTRATION',
      'TRAFFIC_FINES',
      'CUSTOM',
    ] as const;

    for (const subtype of standalone) {
      expect(getExpenseCategoryDefinition(subtype).routingTarget).toBe('EXPENSE');
    }
  });

  it('formats labels and payment methods safely', () => {
    expect(formatExpenseSubtypeLabel('FASTAG_TOLL', 'TOLL')).toBe('FASTag / Toll Charges');
    expect(formatExpenseSubtypeLabel(null, 'ROADSIDE_ASSISTANCE')).toBe('ROADSIDE ASSISTANCE');
    expect(formatPaymentMethodLabel('FASTAG')).toBe('FASTag');
    expect(formatPaymentMethodLabel(null)).toBe('—');
  });
});
