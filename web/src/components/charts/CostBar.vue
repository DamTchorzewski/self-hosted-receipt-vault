<script setup lang="ts">
/**
 * The phone's total cost of ownership in one segmented bar, as in the phone concept: purchase, upgrades and care in
 * the waterfall's colours, each as wide as its share, and the total at the end; every amount sits above its segment
 * and is named under it, without the currency, which the heading names.
 */
import { computed } from "vue";
import { money } from "@/lib/items";

/** The amounts without the currency, which the heading above names: "64,000". */
const whole = new Intl.NumberFormat(undefined, { maximumFractionDigits: 0 });

const props = defineProps<{
  purchase: number;
  upgrades: number;
  care: number;
  paid: number;
  currency: string;
}>();

/** The total's segment takes this share of the bar's growth next to the parts' 100. */
const TOTAL_GROW = 22;

const parts = computed(() => {
  const total = props.paid > 0 ? props.paid : 1;
  return [
    { label: "Purchase", amount: props.purchase, tone: "bg-steel", grow: 0 },
    { label: "Upgrades", amount: props.upgrades, tone: "bg-series-3", grow: 0 },
    { label: "Care", amount: props.care, tone: "bg-series-4", grow: 0 },
    { label: "TCO", amount: props.paid, tone: "bg-primary", grow: TOTAL_GROW },
  ].map((part, i) => (i < 3 ? { ...part, grow: (Math.max(0, part.amount) / total) * 100 } : part));
});
</script>

<template>
  <dl class="flex gap-1" aria-label="Total cost of ownership">
    <div
      v-for="(part, i) in parts"
      :key="part.label"
      class="flex min-w-14 flex-col"
      :class="i === 0 ? 'items-start' : i === parts.length - 1 ? 'items-end' : 'items-center'"
      :style="{ flexGrow: Math.max(part.grow, 0.001), flexBasis: 0 }"
    >
      <dd
        class="figures order-1 truncate font-mono text-[0.8125rem] font-semibold"
        :class="{ 'text-primary': part.label === 'TCO' }"
      >
        <span aria-hidden="true">{{ whole.format(part.amount) }}</span>
        <span class="sr-only">{{ money(part.amount, currency, true) }}</span>
      </dd>
      <span
        class="order-2 mt-1 h-2.5 w-full rounded-full"
        :class="part.amount > 0 ? part.tone : 'bg-raised'"
        aria-hidden="true"
      />
      <dt class="order-3 mt-1.5 text-xs text-muted">{{ part.label }}</dt>
    </div>
  </dl>
</template>
