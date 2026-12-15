import type { DocumentKind, DocumentSummary } from "@/api/documents";

export const KIND_LABELS: Record<DocumentKind, string> = {
  RECEIPT: "Receipt",
  INVOICE: "Invoice",
  WARRANTY: "Warranty card",
  MANUAL: "Manual",
  OTHER: "Other",
};

export const KIND_OPTIONS = (Object.keys(KIND_LABELS) as DocumentKind[]).map((value) => ({
  value,
  label: KIND_LABELS[value],
}));

export const TEXT_SOURCE_LABELS: Record<NonNullable<DocumentSummary["textSource"]>, string> = {
  TEXT_LAYER: "From the PDF's own text",
  OCR: "Read from the image (OCR)",
  NONE: "No text found",
};

/** Marks the API puts around matched words in a snippet (private-use characters, never in real text). */
const MATCH_START = "";
const MATCH_END = "";

export interface SnippetPart {
  text: string;
  match: boolean;
}

/** Splits a search snippet into plain and matched parts, to render the matches as <mark> without HTML. */
export function snippetParts(snippet: string | undefined): SnippetPart[] {
  if (!snippet) return [];
  const parts: SnippetPart[] = [];
  for (const [index, piece] of snippet.split(MATCH_START).entries()) {
    if (index === 0) {
      if (piece) parts.push({ text: piece, match: false });
      continue;
    }
    const [matched = "", rest = ""] = piece.split(MATCH_END);
    if (matched) parts.push({ text: matched, match: true });
    if (rest) parts.push({ text: rest, match: false });
  }
  return parts.map((part) => ({ ...part, text: part.text.replace(/\s+/g, " ") }));
}

const UNITS = ["B", "KB", "MB", "GB"] as const;

/** 1536 → "1.5 KB"; one decimal below 10, none above. */
export function formatBytes(bytes: number): string {
  let value = bytes;
  let unit = 0;
  while (value >= 1024 && unit < UNITS.length - 1) {
    value /= 1024;
    unit++;
  }
  const digits = unit === 0 || value >= 10 ? 0 : 1;
  return `${value.toFixed(digits)} ${UNITS[unit]}`;
}

export function formatDate(iso: string): string {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium" }).format(new Date(iso));
}

/** Files the upload accepts; the server checks the bytes again. */
export const ACCEPTED_FILES = "application/pdf,image/jpeg,image/png,image/tiff,image/webp";
