import type {
  DocumentType,
  ExpenseCategory,
  ExpenseSubtype,
  MaintenanceCategory,
  PaymentMethod,
} from '../../api/types';

export type ExpenseRoutingTarget = 'EXPENSE' | 'FUEL' | 'MAINTENANCE' | 'INSURANCE' | 'PUC';

export interface ExpenseCategoryDefinition {
  subtype: ExpenseSubtype;
  label: string;
  description: string;
  routingTarget: ExpenseRoutingTarget;
  syncSourceLabel: string | null;
  defaultCategory: ExpenseCategory;
  maintenanceCategory?: MaintenanceCategory;
  defaultPaymentMethod: PaymentMethod;
  uploadDocType: DocumentType;
}

export const EXPENSE_CATEGORY_CATALOG: ExpenseCategoryDefinition[] = [
  {
    subtype: 'FASTAG_TOLL',
    label: 'FASTag / Toll Charges',
    description: 'Highway tolls, expressway passes, or FASTag deductions.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'TOLL',
    defaultPaymentMethod: 'FASTAG',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'PUC_CERTIFICATE',
    label: 'PUC Certificate',
    description: 'Emission testing fees and certificate validity tracking.',
    routingTarget: 'PUC',
    syncSourceLabel: 'Records a PUC Certificate and syncs one entry to the expense ledger.',
    defaultCategory: 'PUC',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'PUC_CERTIFICATE',
  },
  {
    subtype: 'TOWING',
    label: 'Towing Charges',
    description: 'Breakdown recovery, flatbed, or towing assistance charges.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'TOWING',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'LOCAL_MECHANIC_REPAIR',
    label: 'Local Mechanic / Repair',
    description: 'Workshop repairs, electrical fixes, or breakdown jobs.',
    routingTarget: 'MAINTENANCE',
    syncSourceLabel: 'Records a Maintenance Record and syncs one entry to the expense ledger.',
    defaultCategory: 'REPAIR',
    maintenanceCategory: 'REPAIR',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'SERVICE_INVOICE',
  },
  {
    subtype: 'FUEL',
    label: 'Fuel',
    description: 'Petrol, diesel, CNG, or EV charging refills with mileage tracking.',
    routingTarget: 'FUEL',
    syncSourceLabel: 'Records a Fuel Log and syncs one entry to the expense ledger.',
    defaultCategory: 'FUEL',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'INSURANCE_PREMIUM',
    label: 'Insurance Premium',
    description: 'Annual comprehensive, third-party, or own-damage policy renewal.',
    routingTarget: 'INSURANCE',
    syncSourceLabel: 'Records an Insurance Policy and syncs one entry to the expense ledger.',
    defaultCategory: 'INSURANCE',
    defaultPaymentMethod: 'NET_BANKING',
    uploadDocType: 'INSURANCE_POLICY',
  },
  {
    subtype: 'PARKING',
    label: 'Parking Charges',
    description: 'Mall, airport, station, or municipal parking fees.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'PARKING',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'WASHING_DETAILING',
    label: 'Vehicle Washing / Detailing',
    description: 'Car wash, interior vacuuming, ceramic coating, or detailing.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'WASHING',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'TYRES_PUNCTURE',
    label: 'Tyres / Puncture Repair',
    description: 'Puncture fixes, wheel alignment, balancing, or tyre replacements.',
    routingTarget: 'MAINTENANCE',
    syncSourceLabel: 'Records a Maintenance Record (Tyres) and syncs one entry to the expense ledger.',
    defaultCategory: 'REPAIR',
    maintenanceCategory: 'TYRES',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'SERVICE_INVOICE',
  },
  {
    subtype: 'BATTERY_REPLACEMENT',
    label: 'Battery Replacement',
    description: 'New starter/auxiliary battery replacement or terminal servicing.',
    routingTarget: 'MAINTENANCE',
    syncSourceLabel: 'Records a Maintenance Record (Battery) and syncs one entry to the expense ledger.',
    defaultCategory: 'REPAIR',
    maintenanceCategory: 'BATTERY',
    defaultPaymentMethod: 'CARD',
    uploadDocType: 'SERVICE_INVOICE',
  },
  {
    subtype: 'SPARE_PARTS',
    label: 'Spare Parts',
    description: 'Over-the-counter wipers, bulbs, filters, belts, or OEM spares.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'PARTS',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'ACCESSORIES',
    label: 'Accessories',
    description: 'Dashcams, mats, seat covers, mounts, chargers, or add-ons.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'ACCESSORY',
    defaultPaymentMethod: 'CARD',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'OIL_LUBRICANTS',
    label: 'Oil and Lubricants',
    description: 'Engine oil top-ups, gear oil, coolant, or brake fluid changes.',
    routingTarget: 'MAINTENANCE',
    syncSourceLabel: 'Records a Maintenance Record (Oil Change) and syncs one entry to the expense ledger.',
    defaultCategory: 'MAINTENANCE',
    maintenanceCategory: 'OIL_CHANGE',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'SERVICE_INVOICE',
  },
  {
    subtype: 'GENERAL_MAINTENANCE',
    label: 'General Maintenance',
    description: 'Scheduled periodic service, multi-point checkups, and labour.',
    routingTarget: 'MAINTENANCE',
    syncSourceLabel: 'Records a Maintenance Record (General Service) and syncs one entry to the expense ledger.',
    defaultCategory: 'MAINTENANCE',
    maintenanceCategory: 'GENERAL_SERVICE',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'SERVICE_INVOICE',
  },
  {
    subtype: 'ROADSIDE_ASSISTANCE',
    label: 'Roadside Assistance',
    description: 'RSA memberships, jump-starts, lockout help, or emergency dispatch.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'ROADSIDE_ASSISTANCE',
    defaultPaymentMethod: 'CARD',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'ROAD_TAX_REGISTRATION',
    label: 'Road Tax / Registration',
    description: 'RTO fees, road tax renewals, hypothecation, or RC transfers.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'TAX',
    defaultPaymentMethod: 'NET_BANKING',
    uploadDocType: 'REGISTRATION_RC',
  },
  {
    subtype: 'TRAFFIC_FINES',
    label: 'Traffic Fines / Penalties',
    description: 'E-challans, parking tickets, or traffic penalty payments.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'FINES',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
  {
    subtype: 'CUSTOM',
    label: 'Other / Custom Expense',
    description: 'Enter any custom vehicle-related expense description.',
    routingTarget: 'EXPENSE',
    syncSourceLabel: null,
    defaultCategory: 'OTHER',
    defaultPaymentMethod: 'UPI',
    uploadDocType: 'EXPENSE_RECEIPT',
  },
];

export const PAYMENT_METHOD_OPTIONS: Array<{ value: PaymentMethod; label: string }> = [
  { value: 'UPI', label: 'UPI' },
  { value: 'FASTAG', label: 'FASTag' },
  { value: 'CARD', label: 'Credit / Debit Card' },
  { value: 'CASH', label: 'Cash' },
  { value: 'NET_BANKING', label: 'Net Banking' },
  { value: 'WALLET', label: 'Wallet' },
  { value: 'OTHER', label: 'Other' },
];

export function getExpenseCategoryDefinition(subtype: ExpenseSubtype): ExpenseCategoryDefinition {
  return (
    EXPENSE_CATEGORY_CATALOG.find((item) => item.subtype === subtype) ??
    EXPENSE_CATEGORY_CATALOG[EXPENSE_CATEGORY_CATALOG.length - 1]
  );
}

export function formatExpenseSubtypeLabel(
  subtype: ExpenseSubtype | null | undefined,
  fallbackCategory: ExpenseCategory
): string {
  if (subtype) {
    const match = EXPENSE_CATEGORY_CATALOG.find((item) => item.subtype === subtype);
    if (match) {
      return match.label;
    }
  }
  return fallbackCategory.replace(/_/g, ' ');
}

export function formatPaymentMethodLabel(method: PaymentMethod | null | undefined): string {
  if (!method) {
    return '—';
  }
  return PAYMENT_METHOD_OPTIONS.find((item) => item.value === method)?.label ?? method;
}
