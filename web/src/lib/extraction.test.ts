import { describe, expect, it } from "vitest";
import { formatMonths, toAmount } from "./extraction";

describe("toAmount", () => {
  it("reads amounts as people type them", () => {
    expect(toAmount("1 249,00")).toBe("1249.00");
    expect(toAmount("1,249.50")).toBe("1249.50");
    expect(toAmount("707.9")).toBe("707.90");
    expect(toAmount("zł 12")).toBe("12.00");
  });

  it("leaves out what is not an amount", () => {
    expect(toAmount("")).toBeUndefined();
    expect(toAmount("abc")).toBeUndefined();
  });
});

describe("formatMonths", () => {
  it("says years when the months make whole years", () => {
    expect(formatMonths("24")).toBe("2 years");
    expect(formatMonths(12)).toBe("1 year");
    expect(formatMonths("3")).toBe("3 months");
    expect(formatMonths("1")).toBe("1 month");
  });
});
