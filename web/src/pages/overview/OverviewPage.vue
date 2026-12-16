<script setup lang="ts">
/**
 * The overview: four figures of the current space and what to do next. The value and yearly cost come from the
 * items, the warranty figures from the coverage periods. Until there is data they say so plainly. Below them, what
 * ends next as a countdown, and the latest documents, or how to add the first one.
 */
import { CalendarClock, Coins, ScanLine, ShieldCheck, TrendingUp } from "lucide-vue-next";
import { computed, ref } from "vue";
import { RouterLink } from "vue-router";
import { useMe } from "@/api/account";
import { useDocuments } from "@/api/documents";
import { useItemTotals } from "@/api/items";
import { useCoverageSummary } from "@/api/warranties";
import DocumentCard from "@/components/documents/DocumentCard.vue";
import EmptyState from "@/components/EmptyState.vue";
import KpiCard from "@/components/KpiCard.vue";
import PageHeader from "@/components/PageHeader.vue";
import CoverageRow from "@/components/warranties/CoverageRow.vue";
import { useCurrentSpace } from "@/lib/space";

const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const money = computed(
  () =>
    new Intl.NumberFormat(undefined, {
      style: "currency",
      currency: space.value?.currency ?? "PLN",
      maximumFractionDigits: 0,
    }),
);
const summary = useCoverageSummary(computed(() => space.value?.id));
const active = computed(() => summary.data.value?.active ?? 0);
const expiring = computed(() => summary.data.value?.endingSoon ?? 0);
const next = computed(() => summary.data.value?.next ?? []);
const totals = useItemTotals(computed(() => space.value?.id));
const value = computed(() => totals.data.value?.value ?? 0);
const perYear = computed(() => totals.data.value?.perYear ?? 0);
const owned = computed(() => totals.data.value?.items ?? 0);
const elsewhere = computed(() => totals.data.value?.inOtherCurrencies ?? 0);
const besides = computed(() =>
  elsewhere.value
    ? ` ${elsewhere.value} ${elsewhere.value === 1 ? "item" : "items"} in other currencies are not counted.`
    : "",
);
const recent = useDocuments(
  computed(() => space.value?.id),
  ref({}),
  4,
);
const latest = computed(() => recent.data.value?.pages[0]?.items ?? []);
</script>

<template>
  <PageHeader
    title="Overview"
    :lead="space ? `What “${space.name}” owns, what it costs, and what ends soon.` : undefined"
  />
  <section aria-label="Figures" class="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
    <KpiCard
      label="Value of your items"
      :value="money.format(value)"
      :note="
        owned
          ? `Today's value of ${owned} ${owned === 1 ? 'item' : 'items'} after depreciation.${besides}`
          : 'Add items to see what they are worth today.'
      "
      :icon="TrendingUp"
    />
    <KpiCard
      label="Active warranties"
      :value="String(active)"
      :unit="active === 1 ? 'item' : 'items'"
      note="Warranties, insurance and dates still running."
      :icon="ShieldCheck"
    />
    <KpiCard
      label="Ending within 30 days"
      :value="String(expiring)"
      :unit="expiring === 1 ? 'item' : 'items'"
      :note="
        expiring > 0 ? 'Check them before the dates pass.' : 'Nothing ends in the next 30 days.'
      "
      :icon="CalendarClock"
      :highlight="expiring > 0"
    />
    <KpiCard
      label="Yearly cost of owning"
      :value="money.format(perYear)"
      unit="/ year"
      :note="
        owned
          ? `Depreciation, repairs, care and insurance of what you own.${besides}`
          : 'Depreciation, repairs, care and insurance, once you add items.'
      "
      :icon="Coins"
    />
  </section>
  <section v-if="next.length" class="mt-10" aria-labelledby="next-title">
    <div class="mb-3 flex items-baseline justify-between gap-3">
      <h2 id="next-title" class="text-lg font-bold">Ending next</h2>
      <RouterLink
        to="/warranties"
        class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
        >All warranties</RouterLink
      >
    </div>
    <ul class="divide-y divide-border rounded-panel border border-border bg-surface">
      <li v-for="coverage in next" :key="coverage.id" class="p-4">
        <CoverageRow :coverage="coverage" show-item />
      </li>
    </ul>
  </section>
  <section v-if="latest.length && space" class="mt-10" aria-labelledby="latest-title">
    <div class="mb-3 flex items-baseline justify-between gap-3">
      <h2 id="latest-title" class="text-lg font-bold">Added lately</h2>
      <RouterLink
        to="/documents"
        class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
        >All documents</RouterLink
      >
    </div>
    <ul class="grid grid-cols-2 gap-4 lg:grid-cols-4">
      <li v-for="document in latest" :key="document.id" class="flex">
        <DocumentCard class="w-full" :space-id="space.id" :document="document" />
      </li>
    </ul>
  </section>
  <div v-else-if="recent.isSuccess.value || recent.isError.value" class="mt-8">
    <EmptyState
      title="Scan your first receipt"
      body="Take a photo or drop a PDF. OwnLedger reads the shop, the date, the total and the warranty, and you confirm what it found."
      :icon="ScanLine"
    >
      <RouterLink
        to="/inbox"
        class="inline-flex h-10 items-center gap-2 rounded-control bg-primary px-4 text-[0.9375rem] font-semibold text-on-primary hover:brightness-110"
        >Open the inbox</RouterLink
      >
    </EmptyState>
  </div>
</template>
