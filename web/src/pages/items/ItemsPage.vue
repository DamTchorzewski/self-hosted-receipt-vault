<script setup lang="ts">
/**
 * The things a space owns as a table (DESIGN.md: tables with sparklines): what each cost, is worth today and costs a
 * month, with the spending of the last twelve months. Sorted by any column; searched by name, filtered by kind.
 */
import {
  FlexRender,
  createColumnHelper,
  createSortedRowModel,
  rowSortingFeature,
  sortFn_alphanumeric,
  tableFeatures,
  useTable,
} from "@tanstack/vue-table";
import { ArrowDown, ArrowUp, ChevronsUpDown, Package, Plus } from "lucide-vue-next";
import { computed, h, ref } from "vue";
import { RouterLink } from "vue-router";
import { useMe } from "@/api/account";
import { useItems, type ItemCategory, type ItemSummary } from "@/api/items";
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";
import ExportMenu from "@/components/items/ExportMenu.vue";
import Sparkline from "@/components/charts/Sparkline.vue";
import SelectField from "@/components/ui/SelectField.vue";
import { formatIsoDate } from "@/lib/extraction";
import { ITEM_CATEGORY_LABELS, ITEM_CATEGORY_OPTIONS, money } from "@/lib/items";
import { useCurrentSpace } from "@/lib/space";

const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const canEdit = computed(() => space.value !== undefined && space.value.role !== "VIEWER");

const q = ref("");
const category = ref<ItemCategory | "">("");
const filter = computed(() => ({
  q: q.value.trim() || undefined,
  category: category.value || undefined,
}));
const items = useItems(spaceId, filter);
const rows = computed(() => items.data.value?.items ?? []);
const filtered = computed(
  () => filter.value.q !== undefined || filter.value.category !== undefined,
);

const features = tableFeatures({
  rowSortingFeature,
  sortedRowModel: createSortedRowModel(),
  sortFns: { alphanumeric: sortFn_alphanumeric },
});
const column = createColumnHelper<typeof features, ItemSummary>();
const columns = column.columns([
  column.accessor("name", { header: "Item", sortFn: "alphanumeric" }),
  column.accessor("purchasedOn", { header: "Bought", sortFn: "alphanumeric" }),
  column.accessor("price", { header: "Price" }),
  column.accessor("value", { header: "Worth today" }),
  column.accessor("perMonth", { header: "Per month" }),
  column.display({ id: "lastYear", header: "Last 12 months" }),
]);
const table = useTable({ features, columns, data: rows });
/** Items ticked for a claim or sale export. */
const chosen = ref<string[]>([]);
function choose(id: string, on: boolean): void {
  chosen.value = on ? [...chosen.value, id] : chosen.value.filter((c) => c !== id);
}

/** Columns shown from a width on; the item and its monthly cost are always there. */
const SHOWN: Record<string, string> = {
  purchasedOn: "hidden md:table-cell",
  price: "hidden lg:table-cell",
  value: "hidden sm:table-cell",
  lastYear: "hidden xl:table-cell",
};
const NUMERIC = new Set(["price", "value", "perMonth"]);

function spentLabel(item: ItemSummary): string {
  const total = item.lastYear.reduce((sum, v) => sum + v, 0);
  const months = item.lastYear.filter((v) => v > 0).length;
  return total === 0
    ? "Nothing spent in the last 12 months"
    : `${money(total, item.currency)} spent in ${months} of the last 12 months`;
}

const categoryOptions = [{ value: "" as const, label: "All kinds" }, ...ITEM_CATEGORY_OPTIONS];
const SortIcon = (direction: false | "asc" | "desc") =>
  h(direction === "asc" ? ArrowUp : direction === "desc" ? ArrowDown : ChevronsUpDown, {
    class: "size-3.5",
    "aria-hidden": "true",
  });
</script>

<template>
  <PageHeader title="Items" lead="The things you own and what each of them really costs.">
    <template #actions>
      <RouterLink
        v-if="canEdit"
        to="/items/new"
        class="inline-flex h-11 items-center gap-2 rounded-control bg-primary px-4 text-[0.9375rem] font-semibold text-on-primary transition-[filter] duration-150 hover:brightness-110"
      >
        <Plus class="size-[1.125rem]" aria-hidden="true" />
        Add an item
      </RouterLink>
    </template>
  </PageHeader>

  <template v-if="spaceId">
    <div v-if="rows.length || filtered" class="mb-5 flex flex-wrap items-end gap-3">
      <div class="grid min-w-0 flex-1 gap-1.5 sm:max-w-xs">
        <label for="item-search" class="sr-only">Search items</label>
        <input
          id="item-search"
          v-model="q"
          type="search"
          placeholder="Search items"
          class="min-h-10 w-full rounded-control border border-border-strong bg-surface px-3 text-[0.9375rem] text-text placeholder:text-muted focus-visible:border-primary"
        />
      </div>
      <SelectField v-model="category" label="Kind of item" hide-label :options="categoryOptions" />
      <div v-if="chosen.length" class="ml-auto flex items-center gap-3">
        <span class="text-sm text-muted" aria-live="polite"
          >{{ chosen.length }} {{ chosen.length === 1 ? "item" : "items" }} chosen</span
        >
        <ExportMenu :space-id="spaceId" :item-ids="chosen" label="Export chosen" />
      </div>
    </div>

    <EmptyState
      v-if="items.isSuccess.value && !rows.length && !filtered"
      title="No items yet"
      body="An item gathers its purchase, services, parts and insurance, and shows its cost per month and what it is worth today. Add one, or open a confirmed receipt and add what it bought."
      :icon="Package"
    >
      <RouterLink
        v-if="canEdit"
        to="/items/new"
        class="inline-flex h-11 items-center gap-2 rounded-control bg-primary px-4 text-[0.9375rem] font-semibold text-on-primary"
      >
        <Plus class="size-[1.125rem]" aria-hidden="true" />
        Add an item
      </RouterLink>
    </EmptyState>

    <p v-else-if="items.isSuccess.value && !rows.length" class="text-muted">
      No item matches. Change the search or the kind.
    </p>

    <div
      v-else-if="rows.length"
      class="overflow-hidden rounded-panel border border-border bg-surface"
    >
      <table class="w-full text-[0.9375rem]">
        <caption class="sr-only">
          Items,
          {{
            rows.length
          }}
          in all
        </caption>
        <thead class="text-left text-sm text-muted">
          <tr
            v-for="group in table.getHeaderGroups()"
            :key="group.id"
            class="border-b border-border"
          >
            <th scope="col" class="w-10 py-2.5 pl-4"><span class="sr-only">Choose</span></th>
            <th
              v-for="header in group.headers"
              :key="header.id"
              scope="col"
              class="px-4 py-2.5 font-semibold"
              :class="[SHOWN[header.column.id], NUMERIC.has(header.column.id) ? 'text-right' : '']"
              :aria-sort="
                header.column.getIsSorted() === 'asc'
                  ? 'ascending'
                  : header.column.getIsSorted() === 'desc'
                    ? 'descending'
                    : undefined
              "
            >
              <button
                v-if="header.column.getCanSort()"
                type="button"
                class="inline-flex items-center gap-1 rounded-control hover:text-text"
                @click="header.column.toggleSorting(header.column.getIsSorted() === 'asc')"
              >
                <FlexRender :header="header" />
                <component :is="SortIcon(header.column.getIsSorted())" />
              </button>
              <FlexRender v-else :header="header" />
            </th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="row in table.getRowModel().rows"
            :key="row.id"
            class="relative border-b border-border transition-colors duration-150 last:border-b-0 hover:bg-raised has-[a:focus-visible]:outline-2 has-[a:focus-visible]:-outline-offset-2 has-[a:focus-visible]:outline-primary"
          >
            <td class="py-3 pl-4 align-top">
              <input
                type="checkbox"
                class="relative z-10 mt-1 size-[1.125rem] accent-primary"
                :checked="chosen.includes(row.original.id)"
                :aria-label="`Choose ${row.original.name}`"
                @change="choose(row.original.id, ($event.target as HTMLInputElement).checked)"
              />
            </td>
            <td class="px-4 py-3">
              <RouterLink
                :to="`/items/${row.original.id}`"
                class="font-semibold after:absolute after:inset-0 after:content-[''] focus-visible:outline-none"
                >{{ row.original.name }}</RouterLink
              >
              <p class="text-sm text-muted">
                {{ ITEM_CATEGORY_LABELS[row.original.category] }}
                <span v-if="row.original.disposedOn">(no longer owned)</span>
              </p>
            </td>
            <td class="px-4 py-3 text-muted" :class="SHOWN.purchasedOn">
              <time :datetime="row.original.purchasedOn">{{
                formatIsoDate(row.original.purchasedOn)
              }}</time>
            </td>
            <td class="px-4 py-3 text-right font-mono tabular-nums" :class="SHOWN.price">
              {{ money(row.original.price, row.original.currency) }}
            </td>
            <td class="px-4 py-3 text-right font-mono tabular-nums" :class="SHOWN.value">
              {{ money(row.original.value, row.original.currency) }}
            </td>
            <td class="px-4 py-3 text-right font-mono font-semibold tabular-nums">
              {{ money(row.original.perMonth, row.original.currency) }}
            </td>
            <td class="px-4 py-3" :class="SHOWN.lastYear">
              <Sparkline :values="row.original.lastYear" :label="spentLabel(row.original)" />
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </template>
</template>
