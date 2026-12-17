import { describe, expect, it } from "vitest";
import type { Fields } from "@/api/extraction";
import { confirmAsRead, formatMonths, toAmount } from "./extraction";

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

describe("confirmAsRead", () => {
  it("keeps the details as read, in the form the API takes", () => {
    const finding = (value: string) => ({
      value,
      confidence: "HIGH" as const,
      source: "RULES" as const,
    });
    const fields = {
      vendor: finding(" Harbour Lane "),
      total: finding("144,00"),
      currency: finding("gbp"),
      warrantyMonths: finding("24"),
      lines: { items: [{ name: "Cordless drill", amount: "129.00" }, { name: " " }] },
    } as unknown as Fields;
    expect(confirmAsRead(fields)).toEqual({
      vendor: "Harbour Lane",
      date: undefined,
      total: "144.00",
      currency: "GBP",
      product: undefined,
      warrantyMonths: 24,
      taxId: undefined,
      number: undefined,
      vat: undefined,
      serialNumber: undefined,
      lines: [
        { name: "Cordless drill", quantity: undefined, unitPrice: undefined, amount: "129.00" },
      ],
    });
  });
});
