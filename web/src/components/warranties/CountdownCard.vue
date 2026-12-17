<script setup lang="ts">
/**
 * One row of the phone's warranty countdown (the phone concept): what it covers, a badge with the days left and a
 * progress bar of the period gone. The badge says the state in words; colour is never the only sign.
 */
import {
  ClipboardCheck,
  Scale,
  ShieldCheck,
  Umbrella,
  Wrench,
  type LucideIcon,
} from "lucide-vue-next";
import { computed } from "vue";
import { RouterLink } from "vue-router";
import type { Coverage, CoverageKind } from "@/api/warranties";
import { COVERAGE_KIND_LABELS, isDue } from "@/lib/warranties";

const props = defineProps<{ coverage: Coverage }>();

const ICONS: Record<CoverageKind, LucideIcon> = {
  WARRANTY: ShieldCheck,
  STATUTORY: Scale,
  INSURANCE: Umbrella,
  INSPECTION: ClipboardCheck,
  SERVICE: Wrench,
};

/** The kind, and the warranty's own name when the card is titled by its item. */
const subtitle = computed(() => {
  const kind = COVERAGE_KIND_LABELS[props.coverage.kind];
  const item = props.coverage.item;
  return item && props.coverage.title !== item.name ? `${kind} · ${props.coverage.title}` : kind;
});
const percent = computed(() => Math.round(props.coverage.progress * 100));
const badge = computed(() => {
  const days = props.coverage.daysLeft;
  if (days < 0) return isDue(props.coverage.kind) ? "overdue" : "ended";
  if (days === 0) return isDue(props.coverage.kind) ? "due today" : "ends today";
  return `${days} ${days === 1 ? "day" : "days"} left`;
});
const urgent = computed(
  () => props.coverage.state === "ENDING" || props.coverage.state === "EXPIRED",
);
const target = computed(() =>
  props.coverage.item ? `/items/${props.coverage.item.id}` : "/warranties",
);
</script>

<template>
  <RouterLink
    :to="target"
    class="grid grid-cols-[2.5rem_minmax(0,1fr)] items-center gap-x-3 gap-y-2 rounded-panel border p-3.5"
    :class="urgent ? 'border-primary/50 bg-primary-wash' : 'border-border bg-surface'"
  >
    <span
      class="row-span-2 grid size-10 place-items-center rounded-control border border-border text-muted"
    >
      <component
        :is="ICONS[coverage.kind]"
        class="size-5"
        :stroke-width="1.75"
        aria-hidden="true"
      />
    </span>
    <span class="flex min-w-0 items-center justify-between gap-2">
      <span class="min-w-0">
        <span class="block truncate font-semibold">{{
          coverage.item?.name ?? coverage.title
        }}</span>
        <span class="block truncate text-xs text-muted">{{ subtitle }}</span>
      </span>
      <span
        class="figures shrink-0 rounded-md border px-2 py-0.5 text-xs font-semibold"
        :class="urgent ? 'border-primary/60 text-primary' : 'border-border text-muted'"
        >{{ badge }}</span
      >
    </span>
    <span
      class="h-1.5 overflow-hidden rounded-full bg-raised"
      role="progressbar"
      :aria-valuenow="percent"
      aria-valuemin="0"
      aria-valuemax="100"
      :aria-label="`${coverage.title}: ${percent} % of the period gone`"
    >
      <span
        class="block h-full rounded-full"
        :class="urgent ? 'bg-primary' : 'bg-steel'"
        :style="{ width: `${percent}%` }"
      />
    </span>
  </RouterLink>
</template>
