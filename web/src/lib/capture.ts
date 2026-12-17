import { ref } from "vue";
import { joinNames } from "./channels";

/**
 * Photos taken with the phone's "Scan a receipt" button, waiting for the inbox: it takes them, has each one
 * straightened, and uploads it to be read (OCR and the details), as if they had been taken there.
 */
export const pendingPhotos = ref<File[]>([]);

/** Takes the photos waiting for the inbox, leaving none. */
export function takePendingPhotos(): File[] {
  const photos = pendingPhotos.value;
  pendingPhotos.value = [];
  return photos;
}

interface Part {
  label: string;
  state: "ON" | "OFF" | "PROBLEM";
}

/** One short line on the optional parts for the phone header: what needs attention, else what is on. */
export function statusLine(parts: Part[]): { tone: "ok" | "warning" | "muted"; text: string } {
  const problems = parts.filter((p) => p.state === "PROBLEM");
  if (problems.length === 1)
    return { tone: "warning", text: `${problems[0]!.label} needs attention` };
  if (problems.length > 1)
    return { tone: "warning", text: `${problems.length} parts need attention` };
  const on = parts.filter((p) => p.state === "ON").map((p) => p.label);
  if (!on.length) return { tone: "muted", text: "Optional parts are off" };
  return { tone: "ok", text: `${joinNames(on)} on` };
}
