import { describe, expect, it } from "vitest";
import { daysLeftText, monthGrid, plusMonths } from "./warranties";

describe("days left", () => {
  it("say when a warranty ends or an inspection is due", () => {
    expect(daysLeftText(12, "WARRANTY")).toBe("ends in 12 days");
    expect(daysLeftText(1, "INSPECTION")).toBe("is due tomorrow");
    expect(daysLeftText(0, "INSURANCE")).toBe("ends today");
    expect(daysLeftText(-1, "SERVICE")).toBe("was due yesterday");
    expect(daysLeftText(-40, "STATUTORY")).toBe("ended 40 days ago");
  });
});

describe("plusMonths", () => {
  it("keeps the day, or takes the last day of a shorter month", () => {
    expect(plusMonths("2026-05-04", 24)).toBe("2028-05-04");
    expect(plusMonths("2026-01-31", 1)).toBe("2026-02-28");
    expect(plusMonths("2027-12-15", 1)).toBe("2028-01-15");
  });
});

describe("monthGrid", () => {
  it("lays out a month in weeks from Monday", () => {
    // December 2026 starts on a Tuesday and ends on a Thursday: five weeks, 30 Nov to 3 Jan.
    const weeks = monthGrid(2026, 11);
    expect(weeks).toHaveLength(5);
    expect(weeks[0]?.[0]).toEqual({ iso: "2026-11-30", inMonth: false });
    expect(weeks[0]?.[1]).toEqual({ iso: "2026-12-01", inMonth: true });
    expect(weeks.at(-1)?.at(-1)).toEqual({ iso: "2027-01-03", inMonth: false });
  });

  it("gives February 2027, which starts on a Monday, exactly four weeks", () => {
    expect(monthGrid(2027, 1)).toHaveLength(4);
  });
});
