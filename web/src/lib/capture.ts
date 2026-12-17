import { ref } from "vue";
import { joinNames } from "./channels";

/**
 * Photos taken with the phone's "Scan receipt" button, waiting for the inbox: it takes them, has each one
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
  id?: string;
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

/**
 * The desktop header's one status, as in the concept: "Active (Local AI online)" with the parts' details a click away;
 * a part with a problem turns it into "Needs attention".
 */
export function systemState(parts: Part[]): { tone: "ok" | "warning"; text: string } {
  const problems = parts.filter((p) => p.state === "PROBLEM").map((p) => p.label);
  if (problems.length) return { tone: "warning", text: `Needs attention (${joinNames(problems)})` };
  const ai = parts.find((p) => p.id === "ai");
  if (ai?.state === "ON") return { tone: "ok", text: `Active (${ai.label} online)` };
  const on = parts.filter((p) => p.state === "ON").map((p) => p.label);
  return { tone: "ok", text: on.length ? `Active (${joinNames(on)} on)` : "Active" };
}
