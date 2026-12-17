<script setup lang="ts">
/**
 * The overview: four figures of the current space and what to do next. The value and yearly cost come from the
 * items, the warranty figures from the coverage periods. Until there is data they say so plainly. Below them, as in
 * the concept: the last receipt read beside the cost of the item that costs the most a year, then the items as a
 * table beside what ends next as a countdown, then the latest documents, or how to add the first one. On a phone it is
 * its own screen, as in the phone concept: the four figures as small tiles, the warranty countdown, where reminders
 * go, and the latest documents; the shell adds the floating "Scan a receipt" button.
 */
import { CalendarClock, Coins, ScanLine, ShieldCheck, TrendingUp } from "lucide-vue-next";
import { computed, ref } from "vue";
import { RouterLink } from "vue-router";
import { useMe } from "@/api/account";
import { useDocuments } from "@/api/documents";
import { useItems, useItemTotals } from "@/api/items";
import Sparkline from "@/components/charts/Sparkline.vue";
import CostSpotlight from "@/components/overview/CostSpotlight.vue";
import LatestReading from "@/components/overview/LatestReading.vue";
import { useCoverageSummary } from "@/api/warranties";
import DocumentCard from "@/components/documents/DocumentCard.vue";
import EmptyState from "@/components/EmptyState.vue";
import KpiCard from "@/components/KpiCard.vue";
import PageHeader from "@/components/PageHeader.vue";
import CoverageRow from "@/components/warranties/CoverageRow.vue";
import CountdownCard from "@/components/warranties/CountdownCard.vue";
import ReminderNote from "@/components/ReminderNote.vue";
import { formatIsoDate } from "@/lib/extraction";
import { ITEM_CATEGORY_LABELS, money as itemMoney } from "@/lib/items";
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
/** The newest document that has been read, for the "last receipt read" panel. */
const lastRead = computed(() => latest.value.find((d) => d.status === "READY") ?? latest.value[0]);
const items = useItems(
  computed(() => space.value?.id),
  ref({}),
);
const owning = computed(() =>
  (items.data.value?.items ?? [])
    .filter((item) => !item.disposedOn)
    .sort((a, b) => b.perYear - a.perYear),
);
const topItem = computed(() => owning.value[0]);
function spent(values: number[], currency: string): string {
  const total = values.reduce((sum, v) => sum + v, 0);
  return total === 0
    ? "Nothing spent in the last 12 months"
    : `${itemMoney(total, currency)} spent in the last 12 months`;
}
</script>

<template>
  <PageHeader
    title="Overview"
    :lead="space ? `What “${space.name}” owns, what it costs, and what ends soon.` : undefined"
    phone-quiet
  />
  <section aria-label="Figures" class="grid grid-cols-2 gap-3 lg:gap-4 xl:grid-cols-4">
    <KpiCard
      label="Value of your items"
      :value="money.format(value)"
      :note="
        owned
          ? `Today's value of ${owned} ${owned === 1 ? 'item' : 'items'} after depreciation.${besides}`
          : 'Add items to see what they are worth today.'
      "
      :short="
        owned ? `${owned} ${owned === 1 ? 'item' : 'items'}, after depreciation` : 'No items yet'
      "
      :icon="TrendingUp"
    />
    <KpiCard
      label="Active warranties"
      :value="String(active)"
      :unit="active === 1 ? 'item' : 'items'"
      note="Warranties, insurance and dates still running."
      :short="`${expiring} ending within 30 days`"
      :icon="ShieldCheck"
    />
    <KpiCard
      label="Ending within 30 days"
      :value="String(expiring)"
      :unit="expiring === 1 ? 'item' : 'items'"
      :note="
        expiring > 0 ? 'Check them before the dates pass.' : 'Nothing ends in the next 30 days.'
      "
      :short="expiring > 0 ? 'Check them before the dates pass' : 'Nothing ends soon'"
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
      short="Depreciation, repairs, care"
      :icon="Coins"
    />
  </section>
  <section v-if="next.length" class="mt-7 lg:hidden" aria-labelledby="countdown-title">
    <div class="mb-3 flex items-baseline justify-between gap-3">
      <h2 id="countdown-title" class="text-lg font-bold">Warranty countdown</h2>
      <RouterLink
        to="/warranties"
        class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
        >All</RouterLink
      >
    </div>
    <ul class="grid gap-2.5">
      <li v-for="coverage in next" :key="coverage.id">
        <CountdownCard :coverage="coverage" />
      </li>
    </ul>
  </section>
  <section v-if="space" class="mt-7 lg:hidden" aria-labelledby="phone-reminders-title">
    <h2 id="phone-reminders-title" class="mb-2 text-lg font-bold">Notifications</h2>
    <ReminderNote />
  </section>
  <div v-if="space && (lastRead || topItem)" class="mt-8 hidden gap-6 lg:grid xl:grid-cols-2">
    <LatestReading v-if="lastRead" :space-id="space.id" :document="lastRead" />
    <CostSpotlight v-if="topItem" :space-id="space.id" :item="topItem" />
  </div>
  <div
    v-if="owning.length || next.length"
    class="mt-8 hidden gap-6 lg:grid"
    :class="owning.length && next.length ? 'xl:grid-cols-[minmax(0,1.6fr)_minmax(0,1fr)]' : ''"
  >
    <section
      v-if="owning.length"
      class="min-w-0 rounded-panel border border-border bg-surface"
      aria-labelledby="items-title"
    >
      <div class="flex items-baseline justify-between gap-3 border-b border-border px-5 py-4">
        <h2 id="items-title" class="text-lg font-bold">Your items</h2>
        <RouterLink
          to="/items"
          class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
          >All items</RouterLink
        >
      </div>
      <table class="w-full text-left text-sm">
        <thead class="text-muted">
          <tr class="border-b border-border">
            <th scope="col" class="px-5 py-2.5 font-medium">Item</th>
            <th scope="col" class="hidden px-3 py-2.5 font-medium md:table-cell">Bought</th>
            <th scope="col" class="hidden px-3 py-2.5 font-medium lg:table-cell">Kind</th>
            <th scope="col" class="px-3 py-2.5 text-right font-medium">Price</th>
            <th scope="col" class="hidden px-3 py-2.5 text-right font-medium sm:table-cell">
              A year
            </th>
            <th scope="col" class="hidden px-5 py-2.5 font-medium xl:table-cell">
              <span class="sr-only">Last 12 months</span>
            </th>
          </tr>
        </thead>
        <tbody class="divide-y divide-border">
          <tr v-for="item in owning.slice(0, 6)" :key="item.id">
            <th scope="row" class="w-[34%] min-w-[8rem] px-5 py-3 font-semibold">
              <RouterLink
                :to="`/items/${item.id}`"
                class="line-clamp-2 underline-offset-4 hover:underline"
                >{{ item.name }}</RouterLink
              >
            </th>
            <td class="hidden px-3 py-3 whitespace-nowrap md:table-cell">
              {{ formatIsoDate(item.purchasedOn) }}
            </td>
            <td class="hidden px-3 py-3 lg:table-cell">
              {{ ITEM_CATEGORY_LABELS[item.category] }}
            </td>
            <td class="px-3 py-3 text-right whitespace-nowrap tabular-nums">
              {{ itemMoney(item.price, item.currency) }}
            </td>
            <td class="hidden px-3 py-3 text-right whitespace-nowrap tabular-nums sm:table-cell">
              {{ itemMoney(item.perYear, item.currency, true) }}
            </td>
            <td class="hidden w-28 px-5 py-3 xl:table-cell">
              <Sparkline :values="item.lastYear" :label="spent(item.lastYear, item.currency)" />
            </td>
          </tr>
        </tbody>
      </table>
    </section>
    <section v-if="next.length" class="min-w-0" aria-labelledby="next-title">
      <div class="mb-3 flex items-baseline justify-between gap-3">
        <h2 id="next-title" class="text-lg font-bold">Ending next</h2>
        <RouterLink
          to="/warranties"
          class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
          >All warranties</RouterLink
        >
      </div>
      <ul class="grid gap-3">
        <li
          v-for="coverage in next"
          :key="coverage.id"
          class="rounded-panel border border-border bg-surface p-4"
        >
          <CoverageRow :coverage="coverage" show-item />
        </li>
      </ul>
    </section>
  </div>
  <section v-if="latest.length && space" class="mt-8 lg:mt-10" aria-labelledby="latest-title">
    <div class="mb-3 flex items-baseline justify-between gap-3">
      <h2 id="latest-title" class="text-lg font-bold">Added lately</h2>
      <RouterLink
        to="/documents"
        class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
        >All documents</RouterLink
      >
    </div>
    <ul class="grid grid-cols-2 gap-3 lg:grid-cols-4 lg:gap-4">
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
