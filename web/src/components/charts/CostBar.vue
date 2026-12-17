<script setup lang="ts">
/**
 * The phone's cost of owning in one line (the phone concept): what was paid as a bar split into purchase, upgrades
 * and care, in the waterfall's colours, with each amount named under its share, and the total at the end.
 */
import { computed } from "vue";
import { money } from "@/lib/items";

const props = defineProps<{
  purchase: number;
  upgrades: number;
  care: number;
  paid: number;
  currency: string;
}>();

const parts = computed(() => {
  const total = props.paid > 0 ? props.paid : 1;
  return [
    { label: "Purchase", amount: props.purchase, tone: "bg-steel" },
    { label: "Upgrades", amount: props.upgrades, tone: "bg-series-3" },
    { label: "Care", amount: props.care, tone: "bg-series-4" },
  ].map((part) => ({ ...part, share: Math.max(0, part.amount) / total }));
});
</script>

<template>
  <div>
    <div class="flex h-2.5 gap-0.5 overflow-hidden rounded-full bg-raised" aria-hidden="true">
      <span
        v-for="part in parts.filter((p) => p.share > 0)"
        :key="part.label"
        class="h-full first:rounded-l-full last:rounded-r-full"
        :class="part.tone"
        :style="{ width: `${Math.max(2, part.share * 100)}%` }"
      />
    </div>
    <dl class="mt-2.5 grid grid-cols-3 gap-x-2 gap-y-2.5 text-xs">
      <div v-for="part in parts" :key="part.label" class="min-w-0">
        <dt class="flex items-center gap-1.5 text-muted">
          <span class="size-2 shrink-0 rounded-full" :class="part.tone" aria-hidden="true" />
          {{ part.label }}
        </dt>
        <dd class="figures mt-0.5 truncate font-mono text-[0.8125rem] font-semibold">
          {{ money(part.amount, currency, true) }}
        </dd>
      </div>
      <div
        class="col-span-3 flex items-baseline justify-between gap-3 border-t border-border pt-2.5"
      >
        <dt class="text-sm text-primary">Paid in all</dt>
        <dd class="figures font-mono text-[0.9375rem] font-semibold text-primary">
          {{ money(paid, currency, true) }}
        </dd>
      </div>
    </dl>
  </div>
</template>
