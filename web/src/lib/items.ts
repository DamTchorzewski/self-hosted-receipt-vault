import type { DepreciationMethod, ExpenseCategory, ItemCategory } from "@/api/items";

export const ITEM_CATEGORY_LABELS: Record<ItemCategory, string> = {
  VEHICLE: "Vehicle",
  ELECTRONICS: "Electronics",
  APPLIANCE: "Appliance",
  TOOL: "Tool",
  FURNITURE: "Furniture",
  SPORT: "Sport and leisure",
  OTHER: "Other",
};

export const EXPENSE_CATEGORY_LABELS: Record<ExpenseCategory, string> = {
  UPGRADE: "Upgrade",
  SERVICE: "Service",
  PARTS: "Parts",
  INSURANCE: "Insurance",
  ENERGY: "Fuel and energy",
  OTHER: "Other",
};

export const DEPRECIATION_LABELS: Record<DepreciationMethod, string> = {
  STRAIGHT_LINE: "The same amount each month",
  DECLINING_BALANCE: "A share of what is left each year",
  NONE: "Keeps its value",
};

export interface DepreciationSuggestion {
  depreciation: DepreciationMethod;
  lifeMonths?: number;
  ratePercent?: number;
  /** Share of the price left at the end, 0 to 1. */
  residualShare: number;
}

/**
 * Where to start for each kind of thing; the owner can change any of it. Cars lose a share of their value each year;
 * electronics and appliances wear out over a few years; furniture lasts.
 */
export const DEPRECIATION_SUGGESTIONS: Record<ItemCategory, DepreciationSuggestion> = {
  VEHICLE: { depreciation: "DECLINING_BALANCE", ratePercent: 15, residualShare: 0 },
  ELECTRONICS: { depreciation: "STRAIGHT_LINE", lifeMonths: 36, residualShare: 0.1 },
  APPLIANCE: { depreciation: "STRAIGHT_LINE", lifeMonths: 96, residualShare: 0.05 },
  TOOL: { depreciation: "STRAIGHT_LINE", lifeMonths: 60, residualShare: 0.1 },
  FURNITURE: { depreciation: "STRAIGHT_LINE", lifeMonths: 120, residualShare: 0.05 },
  SPORT: { depreciation: "DECLINING_BALANCE", ratePercent: 20, residualShare: 0 },
  OTHER: { depreciation: "STRAIGHT_LINE", lifeMonths: 60, residualShare: 0 },
};

export const ITEM_CATEGORY_OPTIONS = Object.entries(ITEM_CATEGORY_LABELS).map(([value, label]) => ({
  value: value as ItemCategory,
  label,
}));

export const EXPENSE_CATEGORY_OPTIONS = Object.entries(EXPENSE_CATEGORY_LABELS).map(
  ([value, label]) => ({ value: value as ExpenseCategory, label }),
);

/** An amount in a currency in the user's locale; whole units for large figures. */
export function money(amount: number, currency: string, whole = false): string {
  try {
    return new Intl.NumberFormat(undefined, {
      style: "currency",
      currency,
      maximumFractionDigits: whole ? 0 : 2,
      minimumFractionDigits: whole ? 0 : 2,
    }).format(amount);
  } catch {
    return `${amount.toFixed(whole ? 0 : 2)} ${currency}`;
  }
}

/** A short amount for a chart label, without the currency: "64K", "5.4K", "27". */
export function amountShort(amount: number): string {
  return new Intl.NumberFormat("en", { notation: "compact", maximumFractionDigits: 1 }).format(
    amount,
  );
}

/** "1 year 6 months", "4 months", "less than a month". */
export function duration(months: number): string {
  const whole = Math.floor(months);
  if (whole < 1) return "less than a month";
  const years = Math.floor(whole / 12);
  const rest = whole % 12;
  const parts: string[] = [];
  if (years) parts.push(years === 1 ? "1 year" : `${years} years`);
  if (rest) parts.push(rest === 1 ? "1 month" : `${rest} months`);
  return parts.join(" ");
}
