<script setup lang="ts">
/**
 * The review of a camera photo before it is uploaded: the receipt's edges are found, shown as four corners that can
 * be dragged (or moved with the arrow keys), and the photo is straightened to them. The photo can also be sent as
 * taken. On a phone it fills the screen; on a desktop it is a dialog.
 */
import {
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from "reka-ui";
import { computed, onBeforeUnmount, ref, watch } from "vue";
import Button from "@/components/ui/Button.vue";
import {
  findCorners,
  scaleQuad,
  straighten,
  straightSize,
  toGrey,
  wholePicture,
  type Point,
  type Quad,
} from "@/lib/edges";

const props = defineProps<{ file: File | null }>();
const emit = defineEmits<{ use: [file: File]; cancel: [] }>();

/** The small copy the edges are looked for in, this many pixels on its longer side. */
const DETECT_SIZE = 360;
const CORNER_NAMES = ["Top left", "Top right", "Bottom right", "Bottom left"] as const;

const open = computed(() => props.file !== null);
const url = ref<string>();
const size = ref({ width: 1, height: 1 });
const quad = ref<Quad>(wholePicture(1, 1));
const found = ref(false);
const working = ref(false);
const frame = ref<HTMLElement>();
let bitmap: ImageBitmap | undefined;

function release(): void {
  if (url.value) URL.revokeObjectURL(url.value);
  url.value = undefined;
  bitmap?.close();
  bitmap = undefined;
}

watch(
  () => props.file,
  async (file) => {
    release();
    if (!file) return;
    url.value = URL.createObjectURL(file);
    try {
      bitmap = await createImageBitmap(file);
    } catch {
      // Not a picture the browser can draw: send it as it is.
      emit("use", file);
      return;
    }
    const { width, height } = bitmap;
    size.value = { width, height };
    const factor = Math.min(1, DETECT_SIZE / Math.max(width, height));
    const small = document.createElement("canvas");
    small.width = Math.max(1, Math.round(width * factor));
    small.height = Math.max(1, Math.round(height * factor));
    const context = small.getContext("2d", { willReadFrequently: true });
    context?.drawImage(bitmap, 0, 0, small.width, small.height);
    const pixels = context?.getImageData(0, 0, small.width, small.height);
    const corners = pixels ? findCorners(toGrey(pixels.data, small.width, small.height)) : null;
    found.value = corners !== null;
    quad.value = corners
      ? scaleQuad(corners, width / small.width)
      : insetQuad(wholePicture(width, height), width, height);
  },
  { immediate: true },
);
onBeforeUnmount(release);

/** With no sheet found, the corners start a little inside the picture so they can be seen and dragged. */
function insetQuad(q: Quad, width: number, height: number): Quad {
  const dx = width * 0.08;
  const dy = height * 0.08;
  return [
    { x: q[0].x + dx, y: q[0].y + dy },
    { x: q[1].x - dx, y: q[1].y + dy },
    { x: q[2].x - dx, y: q[2].y - dy },
    { x: q[3].x + dx, y: q[3].y - dy },
  ];
}

const polygon = computed(() => quad.value.map((p) => `${p.x},${p.y}`).join(" "));
const percent = (p: Point) => ({
  left: `${(p.x / size.value.width) * 100}%`,
  top: `${(p.y / size.value.height) * 100}%`,
});

function move(index: number, to: Point): void {
  const next = [...quad.value] as Quad;
  next[index] = {
    x: Math.min(size.value.width, Math.max(0, to.x)),
    y: Math.min(size.value.height, Math.max(0, to.y)),
  };
  quad.value = next;
}

let dragging = -1;
function grab(index: number, event: PointerEvent): void {
  dragging = index;
  (event.currentTarget as HTMLElement).setPointerCapture(event.pointerId);
}
function drag(event: PointerEvent): void {
  if (dragging < 0 || !frame.value) return;
  const box = frame.value.getBoundingClientRect();
  move(dragging, {
    x: ((event.clientX - box.left) / box.width) * size.value.width,
    y: ((event.clientY - box.top) / box.height) * size.value.height,
  });
}
function drop(): void {
  dragging = -1;
}

const KEYS: Record<string, Point> = {
  ArrowLeft: { x: -1, y: 0 },
  ArrowRight: { x: 1, y: 0 },
  ArrowUp: { x: 0, y: -1 },
  ArrowDown: { x: 0, y: 1 },
};
function nudge(index: number, event: KeyboardEvent): void {
  const step = KEYS[event.key];
  if (!step) return;
  event.preventDefault();
  const amount = (Math.max(size.value.width, size.value.height) / 100) * (event.shiftKey ? 5 : 1);
  const at = quad.value[index] as Point;
  move(index, { x: at.x + step.x * amount, y: at.y + step.y * amount });
}

/** The photo straightened to the corners, as a JPEG with the photo's name. */
async function useStraightened(): Promise<void> {
  const file = props.file;
  if (!file || !bitmap) return;
  working.value = true;
  // Let the "Straightening" state paint before the work blocks the page.
  await new Promise((resolve) => requestAnimationFrame(() => setTimeout(resolve, 0)));
  const { width, height } = size.value;
  const source = document.createElement("canvas");
  source.width = width;
  source.height = height;
  const sourceContext = source.getContext("2d", { willReadFrequently: true });
  sourceContext?.drawImage(bitmap, 0, 0);
  const pixels = sourceContext?.getImageData(0, 0, width, height);
  const target = straightSize(quad.value);
  const out = document.createElement("canvas");
  out.width = target.width;
  out.height = target.height;
  if (pixels) {
    const straight = straighten(
      pixels.data,
      width,
      height,
      quad.value,
      target.width,
      target.height,
    );
    out.getContext("2d")?.putImageData(new ImageData(straight, target.width), 0, 0);
  }
  const blob = await new Promise<Blob | null>((resolve) => out.toBlob(resolve, "image/jpeg", 0.92));
  working.value = false;
  if (!blob) {
    emit("use", file);
    return;
  }
  const name = file.name.replace(/\.[^.]+$/, "") || "photo";
  emit("use", new File([blob], `${name}.jpg`, { type: "image/jpeg", lastModified: Date.now() }));
}

function asTaken(): void {
  if (props.file) emit("use", props.file);
}
</script>

<template>
  <DialogRoot :open="open" @update:open="(value) => !value && emit('cancel')">
    <DialogPortal>
      <DialogOverlay class="fixed inset-0 z-50 bg-black/70" />
      <DialogContent
        class="fixed inset-0 z-50 flex flex-col bg-surface px-4 pt-[calc(env(safe-area-inset-top)+1rem)] pb-[calc(env(safe-area-inset-bottom)+1rem)] text-text lg:inset-auto lg:top-1/2 lg:left-1/2 lg:max-h-[calc(100dvh-1rem)] lg:w-[min(36rem,calc(100vw-1rem))] lg:-translate-x-1/2 lg:-translate-y-1/2 lg:rounded-panel lg:border lg:border-border lg:p-6"
      >
        <DialogTitle class="text-lg font-bold">Straighten the photo</DialogTitle>
        <DialogDescription class="mt-1 text-[0.9375rem] text-muted">
          {{
            found
              ? "The receipt's edges were found. Drag a corner, or focus it and use the arrow keys, if one is off."
              : "No edges were found. Drag the corners to the receipt's corners, or send the photo as taken."
          }}
        </DialogDescription>
        <div class="mt-4 flex min-h-0 flex-1 items-center justify-center">
          <div
            ref="frame"
            class="relative max-h-full touch-none select-none [--photo-height:100dvh] lg:[--photo-height:60dvh]"
            :style="{
              aspectRatio: `${size.width} / ${size.height}`,
              height: size.height >= size.width ? 'min(var(--photo-height), 100%)' : 'auto',
              width: size.height >= size.width ? 'auto' : '100%',
            }"
            @pointermove="drag"
            @pointerup="drop"
            @pointercancel="drop"
          >
            <img v-if="url" :src="url" alt="" class="size-full rounded-control object-fill" />
            <svg
              class="absolute inset-0 size-full"
              :viewBox="`0 0 ${size.width} ${size.height}`"
              preserveAspectRatio="none"
              aria-hidden="true"
            >
              <polygon
                :points="polygon"
                class="text-primary"
                fill="color-mix(in oklch, currentColor 18%, transparent)"
                stroke="currentColor"
                vector-effect="non-scaling-stroke"
                stroke-width="2"
              />
            </svg>
            <button
              v-for="(corner, i) in quad"
              :key="i"
              type="button"
              class="absolute size-11 -translate-x-1/2 -translate-y-1/2 cursor-grab rounded-full focus-visible:outline-none"
              :style="percent(corner)"
              :aria-label="`${CORNER_NAMES[i]} corner`"
              :data-corner="i"
              @pointerdown="grab(i, $event)"
              @keydown="nudge(i, $event)"
            >
              <span
                class="absolute inset-2.5 rounded-full border-2 border-primary bg-surface shadow-md ring-primary ring-offset-2 ring-offset-surface [button:focus-visible>&]:ring-2"
              />
            </button>
          </div>
        </div>
        <div class="mt-4 flex flex-wrap justify-end gap-3">
          <Button variant="quiet" @click="emit('cancel')">Cancel</Button>
          <Button variant="secondary" :disabled="working" @click="asTaken">Send as taken</Button>
          <Button :disabled="working" @click="useStraightened">
            {{ working ? "Straightening…" : "Use straightened" }}
          </Button>
        </div>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
