import { describe, expect, it } from "vitest";
import { safeNext } from "./redirect";

describe("safeNext", () => {
  it("keeps a path of the app", () => {
    expect(safeNext("/invite/oli_abc")).toBe("/invite/oli_abc");
  });

  it.each(["//evil.test", "/\\evil.test", "https://evil.test", undefined, ["/a"]])(
    "refuses %s",
    (next) => {
      expect(safeNext(next)).toBe("/");
    },
  );
});
