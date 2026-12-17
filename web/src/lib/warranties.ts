import type { CoverageKind, CoverageState } from "@/api/warranties";

export const COVERAGE_KIND_LABELS: Record<CoverageKind, string> = {
  WARRANTY: "Warranty",
  STATUTORY: "Statutory warranty",
  INSURANCE: "Insurance",
  INSPECTION: "Inspection",
  SERVICE: "Service",
};

export const COVERAGE_KIND_OPTIONS = (Object.keys(COVERAGE_KIND_LABELS) as CoverageKind[]).map(
  (value) => ({ value, label: COVERAGE_KIND_LABELS[value] }),
);

export const COVERAGE_STATE_LABELS: Record<CoverageState, string> = {
  UPCOMING: "Starts later",
  ACTIVE: "Active",
  ENDING: "Ending soon",
  EXPIRED: "Ended",
};

/** Inspections and service are due; warranties and insurance end. */
export const isDue = (kind: CoverageKind) => kind === "INSPECTION" || kind === "SERVICE";

/**
 * Where to start for each kind: how long it usually lasts and whether it comes back. The statutory warranty
 * (rękojmia) is two years for consumers in the EU; inspections and service come back every year.
 */
export const COVERAGE_DEFAULTS: Record<CoverageKind, { months: number; repeats: boolean }> = {
  WARRANTY: { months: 24, repeats: false },
  STATUTORY: { months: 24, repeats: false },
  INSURANCE: { months: 12, repeats: false },
  INSPECTION: { months: 12, repeats: true },
  SERVICE: { months: 12, repeats: true },
};

/** "ends in 12 days", "is due tomorrow", "ended 3 days ago", from the days left the API counts. */
export function daysLeftText(daysLeft: number, kind: CoverageKind): string {
  const verb = isDue(kind) ? "is due" : "ends";
  if (daysLeft === 0) return `${verb} today`;
  if (daysLeft === 1) return `${verb} tomorrow`;
  if (daysLeft > 1) return `${verb} in ${daysLeft} days`;
  const ago = -daysLeft;
  return `${isDue(kind) ? "was due" : "ended"} ${ago === 1 ? "yesterday" : `${ago} days ago`}`;
}

/** An ISO date plus some months, the way the server does it (the 31st becomes the month's last day). */
export function plusMonths(iso: string, months: number): string {
  const [y, m, d] = iso.split("-").map(Number) as [number, number, number];
  const target = new Date(Date.UTC(y, m - 1 + months, 1));
  const last = new Date(
    Date.UTC(target.getUTCFullYear(), target.getUTCMonth() + 1, 0),
  ).getUTCDate();
  target.setUTCDate(Math.min(d, last));
  return target.toISOString().slice(0, 10);
}

/**
 * How far a warranty of some months from a purchase date has run on a day: when it ends, the days left (negative once
 * it ended) and the share of it used up, 0 to 1.
 */
export function warrantyProgress(
  bought: string,
  months: number,
  today: string,
): { ends: string; daysLeft: number; used: number } {
  const ends = plusMonths(bought, months);
  const day = (iso: string) => Date.parse(`${iso}T00:00:00Z`) / 86_400_000;
  const total = Math.max(1, day(ends) - day(bought));
  const daysLeft = Math.round(day(ends) - day(today));
  return { ends, daysLeft, used: Math.min(1, Math.max(0, (total - daysLeft) / total)) };
}

export const isoDay = (date: Date) =>
  `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;

/** The weeks of a month for a calendar, Monday first; days of the months around it fill the first and last week. */
export function monthGrid(year: number, month: number): { iso: string; inMonth: boolean }[][] {
  const first = new Date(year, month, 1);
  const offset = (first.getDay() + 6) % 7;
  const start = new Date(year, month, 1 - offset);
  const weeks: { iso: string; inMonth: boolean }[][] = [];
  const day = new Date(start);
  do {
    const week = [];
    for (let i = 0; i < 7; i++) {
      week.push({ iso: isoDay(day), inMonth: day.getMonth() === month });
      day.setDate(day.getDate() + 1);
    }
    weeks.push(week);
  } while (day.getMonth() === month);
  return weeks;
}

/**
 * The warranty an item's phone page leads with: a running warranty (or statutory one) ending first, else any running
 * date ending first, else the one that ended last; nothing for an item without dates.
 */
export function leadingCoverage<
  T extends { kind: CoverageKind; state: CoverageState; daysLeft: number },
>(coverages: T[]): T | undefined {
  const running = (c: T) => c.state === "ACTIVE" || c.state === "ENDING";
  const first = (list: T[]) => [...list].sort((a, b) => a.daysLeft - b.daysLeft)[0];
  return (
    first(
      coverages.filter((c) => running(c) && (c.kind === "WARRANTY" || c.kind === "STATUTORY")),
    ) ??
    first(coverages.filter(running)) ??
    [...coverages].sort((a, b) => b.daysLeft - a.daysLeft)[0]
  );
}
