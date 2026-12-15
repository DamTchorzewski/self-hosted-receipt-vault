/** What an export is for: a warranty claim, or selling the items on. */
export type ExportPurpose = "CLAIM" | "SALE";

/** The download of a claim or sale export: a ZIP with the summary and the documents, or the summary PDF alone. */
export function exportUrl(
  spaceId: string,
  itemIds: string[],
  purpose: ExportPurpose,
  format: "zip" | "pdf" = "zip",
): string {
  const query = new URLSearchParams(itemIds.map((id) => ["item", id]));
  query.set("purpose", purpose);
  return `/api/spaces/${spaceId}/exports/items.${format}?${query.toString()}`;
}
