import { describe, expect, it } from "vitest";
import { formatBytes, snippetParts } from "./documents";

describe("snippetParts", () => {
  it("splits matched words from the rest", () => {
    expect(snippetParts("Ręczna piła i łańcuch.")).toEqual([
      { text: "Ręczna ", match: false },
      { text: "piła", match: true },
      { text: " i ", match: false },
      { text: "łańcuch", match: true },
      { text: ".", match: false },
    ]);
  });

  it("keeps text without matches and collapses line breaks", () => {
    expect(snippetParts("SUMA\n  PLN")).toEqual([{ text: "SUMA PLN", match: false }]);
    expect(snippetParts(undefined)).toEqual([]);
  });

  it("never produces HTML from the snippet", () => {
    expect(snippetParts("<b>x</b>").map((p) => p.text)).toEqual(["<b>", "x", "</b>"]);
  });
});

describe("formatBytes", () => {
  it("picks a unit people read", () => {
    expect(formatBytes(512)).toBe("512 B");
    expect(formatBytes(1536)).toBe("1.5 KB");
    expect(formatBytes(37 * 1024)).toBe("37 KB");
    expect(formatBytes(5.25 * 1024 * 1024)).toBe("5.3 MB");
  });
});
