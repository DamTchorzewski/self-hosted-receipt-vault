<script setup lang="ts">
/**
 * One warranty or date in a countdown list (DESIGN.md): what it is, of which item, the days left with a progress bar,
 * and its state with an icon, so colour is never the only sign.
 */
import { CircleAlert, CircleCheck, Clock, FileText, Package, TriangleAlert } from "lucide-vue-next";
import { computed } from "vue";
import { RouterLink } from "vue-router";
import type { Coverage } from "@/api/warranties";
import { formatIsoDate } from "@/lib/extraction";
import { COVERAGE_KIND_LABELS, COVERAGE_STATE_LABELS, daysLeftText } from "@/lib/warranties";

const props = defineProps<{ coverage: Coverage; showItem?: boolean }>();

const STATE_STYLE = {
  UPCOMING: { icon: Clock, text: "text-muted", bar: "bg-steel" },
  ACTIVE: { icon: CircleCheck, text: "text-success", bar: "bg-success" },
  ENDING: { icon: TriangleAlert, text: "text-warning", bar: "bg-warning" },
  EXPIRED: { icon: CircleAlert, text: "text-danger", bar: "bg-danger" },
} as const;

const style = computed(() => STATE_STYLE[props.coverage.state]);
const percent = computed(() => Math.round(props.coverage.progress * 100));
</script>

<template>
  <!-- Laid out by its own width: side by side in the countdown, stacked in the calendar's narrow column. -->
  <div class="@container">
    <div class="grid gap-3 @lg:grid-cols-[minmax(0,1fr)_14rem] @lg:items-center">
      <div class="min-w-0">
        <p class="text-xs font-semibold uppercase tracking-[0.06em] text-muted">
          {{ COVERAGE_KIND_LABELS[coverage.kind] }}
          <span v-if="coverage.repeatMonths" class="normal-case tracking-normal">
            · every {{ coverage.repeatMonths }}
            {{ coverage.repeatMonths === 1 ? "month" : "months" }}</span
          >
        </p>
        <p class="mt-0.5 truncate font-semibold">{{ coverage.title }}</p>
        <div class="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted">
          <RouterLink
            v-if="showItem && coverage.item"
            :to="`/items/${coverage.item.id}`"
            class="inline-flex items-center gap-1 underline-offset-4 hover:text-text hover:underline"
          >
            <Package class="size-3.5" aria-hidden="true" />{{ coverage.item.name }}
          </RouterLink>
          <RouterLink
            v-if="coverage.document"
            :to="`/documents/${coverage.document.id}`"
            class="inline-flex items-center gap-1 underline-offset-4 hover:text-text hover:underline"
          >
            <FileText class="size-3.5" aria-hidden="true" />{{ coverage.document.name }}
          </RouterLink>
          <span v-if="coverage.provider">{{ coverage.provider }}</span>
          <span>{{ formatIsoDate(coverage.startsOn) }} – {{ formatIsoDate(coverage.endsOn) }}</span>
        </div>
      </div>
      <div class="grid gap-1.5">
        <p class="flex items-center justify-between gap-2 text-sm">
          <span class="inline-flex items-center gap-1.5 font-semibold" :class="style.text">
            <component :is="style.icon" class="size-4" aria-hidden="true" />
            {{ COVERAGE_STATE_LABELS[coverage.state] }}
          </span>
          <span class="figures text-muted">{{
            daysLeftText(coverage.daysLeft, coverage.kind)
          }}</span>
        </p>
        <div
          class="h-1.5 overflow-hidden rounded-full bg-raised"
          role="progressbar"
          :aria-valuenow="percent"
          aria-valuemin="0"
          aria-valuemax="100"
          :aria-label="`${coverage.title}: ${percent} % of the period gone`"
        >
          <div class="h-full rounded-full" :class="style.bar" :style="{ width: `${percent}%` }" />
        </div>
        <slot />
      </div>
    </div>
  </div>
</template>
