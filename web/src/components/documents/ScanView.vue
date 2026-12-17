<script setup lang="ts">
/**
 * The scan with what was read marked on it: corner marks around the text, every read line outlined, and the lines
 * that hold a detail (shop, date, total…) filled in bronze, named on hover and for screen readers in the list below.
 */
import { computed } from "vue";
import { thumbnailUrl, type DocumentDetail } from "@/api/documents";
import { DETAIL_LABELS, bounds, markedLines, type ReadDetails } from "@/lib/scan";

const props = defineProps<{
  spaceId: string;
  document: DocumentDetail;
  details: ReadDetails | null;
  /** Where the scan links to: the original. */
  href: string;
  /**
   * A small preview: no list of lines under it, the scan cut to the read text with a margin, and the marks in the
   * scanner's lime.
   */
  bare?: boolean;
}>();

const layout = computed(() => props.document.layout ?? null);
const marks = computed(() =>
  layout.value && props.details ? markedLines(layout.value.lines, props.details) : [],
);
const frame = computed(() =>
  layout.value ? bounds(layout.value.lines, layout.value.width, layout.value.height) : null,
);
/** Corner marks: a quarter of the shorter side of the text box, at most a tenth of the image. */
const corner = computed(() => {
  if (!frame.value || !layout.value) return 0;
  return Math.min(
    Math.min(frame.value.w, frame.value.h) / 4,
    Math.min(layout.value.width, layout.value.height) / 10,
  );
});
/** The part of the scan shown: all of it, or in a preview the read text with a margin around it. */
const view = computed(() => {
  const all = layout.value ? { x: 0, y: 0, w: layout.value.width, h: layout.value.height } : null;
  if (!props.bare || !frame.value || !all) return all;
  const pad = Math.max(frame.value.w, frame.value.h) * 0.08;
  const x = Math.max(0, frame.value.x - pad);
  const y = Math.max(0, frame.value.y - pad);
  return {
    x,
    y,
    w: Math.min(all.w, frame.value.x + frame.value.w + pad) - x,
    h: Math.min(all.h, frame.value.y + frame.value.h + pad) - y,
  };
});
/** Where the image sits in the shown part, in percent, so a cut preview shows the same part as the marks. */
const picture = computed(() => {
  const v = view.value;
  if (!v || !layout.value) return {};
  return {
    left: `${(-v.x / v.w) * 100}%`,
    top: `${(-v.y / v.h) * 100}%`,
    width: `${(layout.value.width / v.w) * 100}%`,
    height: `${(layout.value.height / v.h) * 100}%`,
  };
});
const stroke = computed(() =>
  layout.value ? Math.max(1, Math.min(layout.value.width, layout.value.height) / 300) : 1,
);
const named = computed(() =>
  (layout.value?.lines ?? [])
    .map((line, i) => ({ line, keys: marks.value[i] ?? [] }))
    .filter((entry) => entry.keys.length > 0),
);
const label = (keys: (keyof ReadDetails)[]) => keys.map((k) => DETAIL_LABELS[k]).join(", ");
</script>

<template>
  <figure v-if="layout && document.hasThumbnail" class="m-0">
    <a
      :href="href"
      target="_blank"
      rel="noopener"
      class="relative block w-full overflow-hidden rounded-panel border border-border bg-raised"
      :class="{ 'scan-bare': bare }"
      :style="{ aspectRatio: `${view?.w ?? layout.width} / ${view?.h ?? layout.height}` }"
    >
      <img
        :src="thumbnailUrl(spaceId, document)"
        alt=""
        class="absolute max-w-none object-fill"
        :style="picture"
        decoding="async"
      />
      <svg
        class="absolute inset-0 size-full"
        :viewBox="
          view ? `${view.x} ${view.y} ${view.w} ${view.h}` : `0 0 ${layout.width} ${layout.height}`
        "
        preserveAspectRatio="none"
        aria-hidden="true"
      >
        <g
          v-if="frame"
          :class="bare ? 'text-scan-mark' : 'text-primary'"
          fill="none"
          stroke="currentColor"
          :stroke-width="stroke * 3"
        >
          <path :d="`M${frame.x},${frame.y + corner} V${frame.y} H${frame.x + corner}`" />
          <path
            :d="`M${frame.x + frame.w - corner},${frame.y} H${frame.x + frame.w} V${frame.y + corner}`"
          />
          <path
            :d="`M${frame.x},${frame.y + frame.h - corner} V${frame.y + frame.h} H${frame.x + corner}`"
          />
          <path
            :d="`M${frame.x + frame.w - corner},${frame.y + frame.h} H${frame.x + frame.w} V${frame.y + frame.h - corner}`"
          />
        </g>
        <rect
          v-for="(line, i) in layout.lines"
          :key="i"
          :x="line.x"
          :y="line.y"
          :width="line.w"
          :height="line.h"
          :rx="stroke * 2"
          :class="marks[i]?.length ? 'scan-line-marked' : 'scan-line'"
          :stroke-width="stroke"
        >
          <title v-if="marks[i]?.length">{{ label(marks[i] ?? []) }}: {{ line.text }}</title>
        </rect>
      </svg>
      <span class="sr-only">Open the original of {{ document.title }}</span>
    </a>
    <figcaption v-if="named.length && !bare" class="mt-3">
      <p class="text-sm font-semibold">Read from these lines</p>
      <ul class="mt-1.5 grid gap-1 text-sm" aria-label="Lines the details were read from">
        <li v-for="(entry, i) in named" :key="i" class="flex gap-2">
          <span class="shrink-0 text-muted">{{ label(entry.keys) }}</span>
          <span class="min-w-0 truncate font-mono text-[0.8125rem]">{{ entry.line.text }}</span>
        </li>
      </ul>
    </figcaption>
  </figure>
</template>

<style scoped>
.scan-bare {
  --color-primary: var(--color-scan-mark);
}
.scan-line {
  fill: none;
  stroke: color-mix(in oklch, var(--color-primary) 35%, transparent);
}
.scan-line-marked {
  fill: color-mix(in oklch, var(--color-primary) 28%, transparent);
  stroke: var(--color-primary);
}
</style>
