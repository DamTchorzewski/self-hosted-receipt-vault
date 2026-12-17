import { describe, expect, it } from "vitest";
import { DEPRECIATION_SUGGESTIONS, amountShort, duration } from "./items";

describe("duration", () => {
  it("says years and months as people do", () => {
    expect(duration(18)).toBe("1 year 6 months");
    expect(duration(24.6)).toBe("2 years");
    expect(duration(1)).toBe("1 month");
    expect(duration(0.4)).toBe("less than a month");
  });
});

describe("depreciation suggestions", () => {
  it("give every method the number it needs", () => {
    for (const suggestion of Object.values(DEPRECIATION_SUGGESTIONS)) {
      if (suggestion.depreciation === "STRAIGHT_LINE")
        expect(suggestion.lifeMonths).toBeGreaterThan(0);
      if (suggestion.depreciation === "DECLINING_BALANCE")
        expect(suggestion.ratePercent).toBeGreaterThan(0);
    }
  });
});

describe("short amounts", () => {
  it("shortens thousands for a chart label", () => {
    expect(amountShort(64000)).toBe("64K");
    expect(amountShort(5415)).toBe("5.4K");
    expect(amountShort(27)).toBe("27");
  });
});
