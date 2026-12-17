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
    <h2 id="spotlight-title" class="border-b border-border px-5 py-4 text-lg font-bold">
      Asset TCO &amp; depreciation matrix
    </h2>
    <div class="grid flex-1 content-start gap-5 p-5">
      <div class="flex items-center gap-4 border-b border-border pb-4">
        <span
          class="grid size-14 shrink-0 place-items-center rounded-control border border-border text-muted"
        >
          <Package class="size-6" :stroke-width="1.5" aria-hidden="true" />
        </span>
        <div class="min-w-0 flex-1">
          <p class="text-sm text-muted">Selected item · costs the most a year</p>
          <p class="truncate text-lg font-bold">{{ item.name }}</p>
          <p class="truncate text-sm text-muted">
            {{ ITEM_CATEGORY_LABELS[item.category] }} ·
            {{ money(item.perYear, item.currency, true) }} a year
          </p>
        </div>
        <RouterLink
          :to="`/items/${item.id}`"
          class="inline-flex h-10 shrink-0 items-center rounded-control border border-border-strong px-4 text-sm font-semibold hover:bg-raised"
          >View details<span class="sr-only"> of {{ item.name }}</span></RouterLink
        >
      </div>
      <div v-if="costs" class="grid gap-5 md:grid-cols-2 md:divide-x md:divide-border">
        <div class="min-w-0 md:pr-5">
          <h3 class="mb-1 text-sm font-semibold">
            Total cost of ownership
            <span class="font-normal text-muted">({{ item.currency }})</span>
          </h3>
          <CostWaterfall
            compact
            :purchase="costs.purchase"
            :upgrades="costs.upgrades"
            :care="costs.care"
            :paid="costs.paid"
            :currency="item.currency"
          />
        </div>
        <div class="min-w-0 md:pl-5">
          <h3 class="mb-1 text-sm font-semibold">Depreciation curve</h3>
          <ValueCurve
            compact
            :points="costs.curve"
            :today="item.disposedOn ?? today"
            :value="costs.value"
            :currency="item.currency"
          />
        </div>
      </div>
      <p v-else class="text-muted">Loading the costs…</p>
      <div class="grid gap-5 border-t border-border pt-4 md:grid-cols-2">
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
          <ReminderNote compact />
        </div>
      </div>
    </div>
  </section>
</template>
