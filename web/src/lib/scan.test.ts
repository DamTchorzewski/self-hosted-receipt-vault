import { describe, expect, it } from "vitest";
import { bounds, markedLines, previewCrop, type ScanLine } from "./scan";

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

describe("previewCrop", () => {
  it("heightens a wide block of text to the preview's shape, around its middle", () => {
    const crop = previewCrop({ x: 100, y: 500, w: 400, h: 200 }, 1000, 1400, 0.8);
    expect(crop.w / crop.h).toBeCloseTo(0.8, 5);
    expect(crop.y + crop.h / 2).toBeCloseTo(600, 5);
  });

  it("stays inside the image", () => {
    const crop = previewCrop({ x: 0, y: 0, w: 900, h: 100 }, 1000, 600, 0.8);
    expect(crop.y).toBeGreaterThanOrEqual(0);
    expect(crop.h).toBeLessThanOrEqual(600);
    expect(crop.x + crop.w).toBeLessThanOrEqual(1000);
  });
});
