import { describe, expect, it } from "vitest";
import { pendingPhotos, statusLine, systemState, takePendingPhotos } from "./capture";

describe("takePendingPhotos", () => {
  it("hands the waiting photos over once", () => {
    const photo = new File(["x"], "receipt.jpg", { type: "image/jpeg" });
    pendingPhotos.value = [photo];
    expect(takePendingPhotos()).toEqual([photo]);
    expect(takePendingPhotos()).toEqual([]);
  });
});

describe("statusLine", () => {
  it("names what is on", () => {
    expect(
      statusLine([
        { label: "OCR", state: "ON" },
        { label: "Local AI", state: "ON" },
        { label: "Reminders", state: "OFF" },
      ]),
    ).toEqual({ tone: "ok", text: "OCR and Local AI on" });
  });

  it("puts a problem first", () => {
    expect(
      statusLine([
        { label: "OCR", state: "ON" },
        { label: "Local AI", state: "PROBLEM" },
      ]),
    ).toEqual({ tone: "warning", text: "Local AI needs attention" });
    expect(
      statusLine([
        { label: "OCR", state: "PROBLEM" },
        { label: "Local AI", state: "PROBLEM" },
      ]).text,
    ).toBe("2 parts need attention");
  });

  it("says when every optional part is off", () => {
    expect(statusLine([{ label: "OCR", state: "OFF" }]).tone).toBe("muted");
  });
});

describe("systemState", () => {
  it("names the local AI when it is online", () => {
    expect(
      systemState([
        { id: "ai", label: "Local AI", state: "ON" },
        { id: "ocr", label: "OCR", state: "ON" },
      ]),
    ).toEqual({ tone: "ok", text: "Active (Local AI online)" });
  });

  it("names what is on without the AI, and nothing when all is off", () => {
    expect(systemState([{ id: "ocr", label: "OCR", state: "ON" }]).text).toBe("Active (OCR on)");
    expect(systemState([{ id: "ocr", label: "OCR", state: "OFF" }]).text).toBe("Active");
  });

  it("puts a problem first", () => {
    expect(
      systemState([
        { id: "ai", label: "Local AI", state: "ON" },
        { id: "ocr", label: "OCR", state: "PROBLEM" },
      ]),
    ).toEqual({ tone: "warning", text: "Needs attention (OCR)" });
  });
});
