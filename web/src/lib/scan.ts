/**
 * Which lines of a scan hold the details that were read, so the document page can mark them: the shop, the tax id,
 * the number, the date, the total, VAT, the product, the serial number and the bought lines. Pure.
 */

export interface ScanLine {
  text: string;
  x: number;
  y: number;
  w: number;
  h: number;
}

/** The details as the API gives them: plain values (amounts with a dot, dates as yyyy-mm-dd). */
export interface ReadDetails {
  vendor?: string;
  taxId?: string;
  number?: string;
  date?: string;
  total?: string;
  vat?: string;
  product?: string;
  serialNumber?: string;
  lines?: string[];
}

export const DETAIL_LABELS: Record<keyof ReadDetails, string> = {
  vendor: "Shop",
  taxId: "Tax id",
  number: "Number",
  date: "Date",
  total: "Total",
  vat: "VAT",
  product: "Item",
  serialNumber: "Serial number",
  lines: "Bought",
};

/** Lower case, no accents (ł too), single spaces. */
export function plain(text: string): string {
  return text
    .toLowerCase()
    .replaceAll("ł", "l")
    .normalize("NFD")
    .replace(/\p{M}/gu, "")
    .replace(/\s+/g, " ")
    .trim();
}

const digits = (text: string) => text.replace(/\D/g, "");

/** "707.99" matches 707,99 / 707.99 / 707 99 and "1234.50" also 1 234,50. */
function amountPattern(value: string): RegExp | null {
  const match = /^-?(\d+)(?:\.(\d{1,2}))?$/.exec(value.trim());
  if (!match) return null;
  const whole = (match[1] ?? "").replace(/\B(?=(\d{3})+(?!\d))/g, "[ ., ']?");
  const cents = (match[2] ?? "00").padEnd(2, "0");
  return new RegExp(`(?<![\\d])${whole}[.,\\s]${cents}(?!\\d)`);
}

const MONTHS = [
  ["jan", "sty"],
  ["feb", "lut"],
  ["mar", "mar"],
  ["apr", "kwi"],
  ["may", "maj"],
  ["jun", "cze"],
  ["jul", "lip"],
  ["aug", "sie"],
  ["sep", "wrz"],
  ["oct", "paz"],
  ["nov", "lis"],
  ["dec", "gru"],
];

/** "2026-03-03" matches 03.03.2026, 3.03.2026, 2026-03-03, 03/03/26, 3 March 2026, 3 mar 2026. */
function dateMatches(value: string, line: string): boolean {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value);
  if (!match) return false;
  const [, y = "", m = "", d = ""] = match;
  const day = String(Number(d));
  const month = String(Number(m));
  const sep = "[./-]";
  const numeric = new RegExp(
    `(?<!\\d)(?:0?${day}${sep}0?${month}${sep}(?:${y}|${y.slice(2)})|${y}${sep}${m}${sep}${d})(?!\\d)`,
  );
  if (numeric.test(line)) return true;
  const names = MONTHS[Number(m) - 1] ?? [];
  return names.some((name) =>
    new RegExp(`(?<!\\d)0?${day}\\.? ${name}[a-z]*\\.? ${y}(?!\\d)`).test(line),
  );
}

/** For each line of the scan, the details it holds (empty when none). */
export function markedLines(lines: ScanLine[], details: ReadDetails): (keyof ReadDetails)[][] {
  const texts: [keyof ReadDetails, string][] = [];
  for (const key of ["vendor", "number", "product", "serialNumber"] as const) {
    const value = details[key];
    if (value && plain(value).length >= 3) texts.push([key, plain(value)]);
  }
  const bought = (details.lines ?? []).map(plain).filter((name) => name.length >= 4);
  const taxDigits = details.taxId ? digits(details.taxId) : "";
  const amounts: [keyof ReadDetails, RegExp][] = [];
  for (const key of ["total", "vat"] as const) {
    const pattern = details[key] ? amountPattern(details[key] ?? "") : null;
    if (pattern) amounts.push([key, pattern]);
  }
  return lines.map((line) => {
    const text = plain(line.text);
    const found = new Set<keyof ReadDetails>();
    for (const [key, value] of texts) {
      if (text.includes(value) || (value.length > 12 && text.length >= 6 && value.includes(text)))
        found.add(key);
    }
    if (taxDigits.length >= 8 && digits(line.text).includes(taxDigits)) found.add("taxId");
    if (details.date && dateMatches(details.date, text)) found.add("date");
    for (const [key, pattern] of amounts) if (pattern.test(text)) found.add(key);
    if (bought.some((name) => text.includes(name) || (text.length >= 6 && name.includes(text))))
      found.add("lines");
    return [...found];
  });
}

/** The box around every line, with a margin, for the corner marks of the scan frame. */
export function bounds(
  lines: ScanLine[],
  width: number,
  height: number,
): { x: number; y: number; w: number; h: number } | null {
  if (!lines.length) return null;
  const margin = Math.round(Math.min(width, height) * 0.025);
  const left = Math.max(0, Math.min(...lines.map((l) => l.x)) - margin);
  const top = Math.max(0, Math.min(...lines.map((l) => l.y)) - margin);
  const right = Math.min(width, Math.max(...lines.map((l) => l.x + l.w)) + margin);
  const bottom = Math.min(height, Math.max(...lines.map((l) => l.y + l.h)) + margin);
  return { x: left, y: top, w: right - left, h: bottom - top };
}

interface Box {
  x: number;
  y: number;
  w: number;
  h: number;
}

/**
 * The part of a scan a small preview shows: the read text with a margin, widened or heightened around its middle to
 * the preview's shape (width / height) so the receipt fills it, kept inside the image.
 */
export function previewCrop(text: Box, width: number, height: number, aspect: number): Box {
  const pad = Math.max(text.w, text.h) * 0.08;
  let w = Math.min(width, text.w + 2 * pad);
  let h = Math.min(height, text.h + 2 * pad);
  if (w / h > aspect) h = Math.min(height, w / aspect);
  else w = Math.min(width, h * aspect);
  const centre = (start: number, size: number, part: number, whole: number) =>
    Math.min(Math.max(0, start + size / 2 - part / 2), whole - part);
  return { x: centre(text.x, text.w, w, width), y: centre(text.y, text.h, h, height), w, h };
}
