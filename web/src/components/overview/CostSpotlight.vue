<script setup lang="ts">
/**
 * The overview's cost panel for one item (the one that costs the most a year): what it has cost, as the waterfall
 * from the item page, its value over time, the documents it is connected to, and where reminders go.
 */
import { Package } from "lucide-vue-next";
import { computed } from "vue";
import { RouterLink } from "vue-router";
import { useItem, type ItemSummary } from "@/api/items";
import { useCoverages } from "@/api/warranties";
import ReminderNote from "@/components/ReminderNote.vue";
import ConnectedDocuments from "@/components/items/ConnectedDocuments.vue";
import CostWaterfall from "@/components/charts/CostWaterfall.vue";
import ValueCurve from "@/components/charts/ValueCurve.vue";
import { ITEM_CATEGORY_LABELS, money } from "@/lib/items";

const props = defineProps<{ spaceId: string; item: ItemSummary }>();

const detail = useItem(
  computed(() => props.spaceId),
  computed(() => props.item.id),
);
const costs = computed(() => detail.data.value?.costs);
const coverages = useCoverages(
  computed(() => props.spaceId),
  computed(() => ({ item: props.item.id })),
);
const today = new Date().toISOString().slice(0, 10);
</script>

<template>
  <section
    class="flex flex-col rounded-panel border border-border bg-surface"
    aria-labelledby="spotlight-title"
  >
    <div class="flex items-center justify-between gap-3 border-b border-border px-5 py-4">
      <h2 id="spotlight-title" class="text-lg font-bold">Cost of owning</h2>
      <RouterLink
        :to="`/items/${item.id}`"
        class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
        >Open the item</RouterLink
      >
    </div>
    <div class="grid flex-1 content-start gap-5 p-5">
      <div class="flex items-center gap-4 border-b border-border pb-4">
        <span
          class="grid size-14 shrink-0 place-items-center rounded-control border border-border text-muted"
        >
          <Package class="size-6" :stroke-width="1.5" aria-hidden="true" />
        </span>
        <div class="min-w-0">
          <p class="text-sm text-muted">Costs the most a year</p>
          <p class="truncate text-lg font-bold">{{ item.name }}</p>
          <p class="text-sm text-muted">
            {{ ITEM_CATEGORY_LABELS[item.category] }} ·
            {{ money(item.perYear, item.currency, true) }} a year
          </p>
        </div>
      </div>
      <div v-if="costs" class="grid gap-5 sm:grid-cols-2 xl:grid-cols-1 2xl:grid-cols-2">
        <div class="min-w-0">
          <h3 class="mb-2 text-sm font-semibold">What it has cost</h3>
          <CostWaterfall
            :purchase="costs.purchase"
            :upgrades="costs.upgrades"
            :care="costs.care"
            :paid="costs.paid"
            :currency="item.currency"
          />
        </div>
        <div class="min-w-0">
          <h3 class="mb-2 text-sm font-semibold">Value over time</h3>
          <ValueCurve
            :points="costs.curve"
            :today="item.disposedOn ?? today"
            :value="costs.value"
            :currency="item.currency"
          />
        </div>
      </div>
      <p v-else class="text-muted">Loading the costs…</p>
      <div class="grid gap-5 border-t border-border pt-4 sm:grid-cols-2">
        <div class="min-w-0">
          <h3 class="mb-2 text-sm font-semibold">Connected documents</h3>
          <ConnectedDocuments
            v-if="detail.data.value && coverages.data.value"
            :item="detail.data.value"
            :coverages="coverages.data.value.coverages"
          />
        </div>
        <div class="min-w-0">
          <h3 class="mb-2 text-sm font-semibold">Notifications</h3>
          <ReminderNote />
        </div>
      </div>
    </div>
  </section>
</template>
