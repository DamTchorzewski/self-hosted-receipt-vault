import { describe, expect, it } from "vitest";
import { connectedDocuments } from "./connections";

describe("connectedDocuments", () => {
  it("lists the receipt, the expense documents and the warranty documents once each", () => {
    const documents = connectedDocuments(
      {
        document: { id: "r", title: "Invoice FV/1" },
        expenses: [
          { category: "SERVICE", document: { id: "s", title: "Service 2025" } },
          { category: "PARTS" },
          { category: "SERVICE", document: { id: "s", title: "Service 2025" } },
        ],
      },
      [
        { kind: "WARRANTY", document: { id: "r", name: "Invoice FV/1" } },
        { kind: "INSURANCE", document: { id: "p", name: "Policy" } },
        { kind: "INSPECTION" },
      ],
    );
    expect(documents).toEqual([
      { id: "r", title: "Invoice FV/1", roles: ["Receipt", "Warranty"] },
      { id: "s", title: "Service 2025", roles: ["Service"] },
      { id: "p", title: "Policy", roles: ["Insurance"] },
    ]);
  });

  it("is empty for an item without documents", () => {
    expect(connectedDocuments({ expenses: [] }, [])).toEqual([]);
  });
});
