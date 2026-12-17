import type { ExpenseCategory } from "@/api/items";
import type { CoverageKind } from "@/api/warranties";
import { EXPENSE_CATEGORY_LABELS } from "./items";
import { COVERAGE_KIND_LABELS } from "./warranties";

export interface ConnectedDocument {
  id: string;
  title: string;
  /** What the document is to the item: "Receipt", "Service", "Warranty"…, each once. */
  roles: string[];
}

/**
 * Every document an item is connected to: its receipt, the documents of its expenses and of its warranties and dates,
 * each once, in that order.
 */
export function connectedDocuments(
  item: {
    document?: { id: string; title: string };
    expenses: { category: ExpenseCategory; document?: { id: string; title: string } }[];
  },
  coverages: { kind: CoverageKind; document?: { id: string; name: string } }[],
): ConnectedDocument[] {
  const found = new Map<string, ConnectedDocument>();
  const add = (id: string, title: string, role: string) => {
    const known = found.get(id);
    if (!known) found.set(id, { id, title, roles: [role] });
    else if (!known.roles.includes(role)) known.roles.push(role);
  };
  if (item.document) add(item.document.id, item.document.title, "Receipt");
  for (const expense of item.expenses)
    if (expense.document)
      add(expense.document.id, expense.document.title, EXPENSE_CATEGORY_LABELS[expense.category]);
  for (const coverage of coverages)
    if (coverage.document)
      add(coverage.document.id, coverage.document.name, COVERAGE_KIND_LABELS[coverage.kind]);
  return [...found.values()];
}
