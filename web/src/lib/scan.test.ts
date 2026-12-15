import { describe, expect, it } from "vitest";
import { bounds, markedLines, type ScanLine } from "./scan";

const line = (text: string, y = 0): ScanLine => ({ text, x: 10, y, w: 100, h: 10 });

describe("markedLines", () => {
  const lines = [
    line("SKLEP NARZĘDZIOWY ŻURAW", 0),
    line("NIP 525-000-00-00", 20),
    line("Data: 03.03.2026 12:41", 40),
    line("Piła łańcuchowa 1 x 699,99", 60),
    line("SUMA PLN 707,99", 80),
    line("PTU A 23% 132,38", 100),
    line("Dziękujemy", 120),
  ];

  it("finds each detail on its line, Polish letters and number formats aside", () => {
    const marks = markedLines(lines, {
      vendor: "Sklep Narzędziowy Żuraw",
      taxId: "5250000000",
      date: "2026-03-03",
      total: "707.99",
      vat: "132.38",
      lines: ["Piła łańcuchowa"],
    });
    expect(marks).toEqual([["vendor"], ["taxId"], ["date"], ["lines"], ["total"], ["vat"], []]);
  });

  it("reads English dates and thousands", () => {
    const marks = markedLines([line("Date: 3 March 2026"), line("Total GBP 1,234.50")], {
      date: "2026-03-03",
      total: "1234.5",
    });
    expect(marks).toEqual([["date"], ["total"]]);
  });

  it("does not mark an amount inside a longer number", () => {
    expect(markedLines([line("Kod 1707,991")], { total: "707.99" })).toEqual([[]]);
  });
});

describe("bounds", () => {
  it("surrounds every line with a margin, inside the image", () => {
    expect(bounds([line("a", 5), line("b", 50)], 200, 400)).toEqual({ x: 5, y: 0, w: 110, h: 65 });
    expect(bounds([], 10, 10)).toBeNull();
  });
});
