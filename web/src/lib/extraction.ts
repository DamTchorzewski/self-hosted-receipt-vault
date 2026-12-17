import type { Confidence, ConfirmationInput, Fields, FindingSource } from "@/api/extraction";

/** High / Check / Low, as DESIGN.md asks: a word and an icon, never a percentage. */
export const CONFIDENCE_LABELS: Record<Confidence, string> = {
  HIGH: "High",
  CHECK: "Check",
  LOW: "Low",
};

export const SOURCE_LABELS: Record<FindingSource, string> = {
  RULES: "Read by the rules",
  AI: "Read by the local AI",
  MEMORY: "Remembered from your corrections",
  USER: "Typed by you",
};

/** The fields in the order the review shows them; the first five are the large tiles. */
export const FIELD_ORDER = [
  "vendor",
  "date",
  "total",
  "product",
  "warrantyMonths",
  "taxId",
  "number",
  "vat",
  "serialNumber",
] as const satisfies readonly (keyof Omit<Fields, "lines" | "currency">)[];

export type FieldName = (typeof FIELD_ORDER)[number];

export const FIELD_LABELS: Record<FieldName | "currency", string> = {
  vendor: "Shop",
  date: "Date",
  total: "Total",
  product: "Item",
  warrantyMonths: "Warranty",
  taxId: "Tax id",
  number: "Number",
  vat: "VAT",
  serialNumber: "Serial number",
  currency: "Currency",
};

/** Amounts in the user's locale with tabular figures; a currency only when it is known. */
export function formatMoney(
  amount: string | number | undefined | null,
  currency?: string | null,
): string {
  if (amount === undefined || amount === null || amount === "") return "";
  const value = typeof amount === "number" ? amount : Number(amount);
  if (Number.isNaN(value)) return String(amount);
  if (currency) {
    try {
      return new Intl.NumberFormat(undefined, { style: "currency", currency }).format(value);
    } catch {
      // an unknown code: fall back to the number
    }
  }
  return new Intl.NumberFormat(undefined, {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(value);
}

export function formatMonths(months: string | number | undefined | null): string {
  if (months === undefined || months === null || months === "") return "";
  const value = Number(months);
  if (value % 12 === 0) {
    const years = value / 12;
    return years === 1 ? "1 year" : `${years} years`;
  }
  return value === 1 ? "1 month" : `${value} months`;
}

export function formatIsoDate(date: string | undefined | null): string {
  if (!date) return "";
  const [year, month, day] = date.split("-").map(Number);
  if (!year || !month || !day) return date;
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(
    new Date(year, month - 1, day),
  );
}

/** An amount typed by a person ("1 249,00") as the API takes it ("1249.00"); empty or not a number → undefined. */
export function toAmount(text: string): string | undefined {
  const cleaned = text.replace(/[\s ]/g, "").replace(/[^\d,.-]/g, "");
  if (!cleaned) return undefined;
  const normalized =
    cleaned.includes(",") && cleaned.includes(".")
      ? cleaned.replace(/,/g, "")
      : cleaned.replace(",", ".");
  const value = Number(normalized);
  return Number.isFinite(value) ? value.toFixed(2) : undefined;
}

/** The details as they were read, to confirm them unchanged (the phone scan's "Save to vault"). */
export function confirmAsRead(fields: Fields): ConfirmationInput {
  const text = (value: string | undefined) => (value?.trim() ? value.trim() : undefined);
  const months = Number.parseInt(fields.warrantyMonths?.value ?? "", 10);
  return {
    vendor: text(fields.vendor?.value),
    date: text(fields.date?.value),
    total: toAmount(fields.total?.value ?? ""),
    currency: text(fields.currency?.value)?.toUpperCase(),
    product: text(fields.product?.value),
    warrantyMonths: Number.isFinite(months) && months > 0 ? months : undefined,
    taxId: text(fields.taxId?.value),
    number: text(fields.number?.value),
    vat: toAmount(fields.vat?.value ?? ""),
    serialNumber: text(fields.serialNumber?.value),
    lines: fields.lines.items
      .filter((line) => line.name.trim() !== "")
      .map((line) => ({
        name: line.name.trim(),
        quantity: text(line.quantity?.replace(",", ".")),
        unitPrice: toAmount(line.unitPrice ?? ""),
        amount: toAmount(line.amount ?? ""),
      })),
  };
}
