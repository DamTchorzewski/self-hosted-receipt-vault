<script setup lang="ts">
/**
 * One item and what it really costs (DESIGN.md: TCO and depreciation): what was paid and what it is worth, the cost
 * of owning it per month and per year, a waterfall of purchase + upgrades + care, its value over time, and its
 * expenses with their receipts.
 */
import {
  ArrowLeft,
  CalendarClock,
  Coins,
  FileText,
  Pencil,
  Plus,
  Receipt,
  Trash2,
  TrendingDown,
} from "lucide-vue-next";
import { computed, reactive, ref } from "vue";
import { RouterLink, useRoute, useRouter } from "vue-router";
import { useMe } from "@/api/account";
import { ApiProblem, problemMessage } from "@/api/client";
import { useDocuments } from "@/api/documents";
import {
  useAddExpense,
  useChangeExpense,
  useDeleteExpense,
  useDeleteItem,
  useItem,
  type ExpenseCategory,
  type ExpenseView,
} from "@/api/items";
import { useCoverages } from "@/api/warranties";
import ConfirmDialog from "@/components/ConfirmDialog.vue";
import CoverageForm from "@/components/warranties/CoverageForm.vue";
import CoverageRow from "@/components/warranties/CoverageRow.vue";
import EmptyState from "@/components/EmptyState.vue";
import KpiCard from "@/components/KpiCard.vue";
import CostWaterfall from "@/components/charts/CostWaterfall.vue";
import ValueCurve from "@/components/charts/ValueCurve.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import SelectField from "@/components/ui/SelectField.vue";
import TextField from "@/components/ui/TextField.vue";
import ExportMenu from "@/components/items/ExportMenu.vue";
import { formatIsoDate, toAmount } from "@/lib/extraction";
import {
  DEPRECIATION_LABELS,
  EXPENSE_CATEGORY_LABELS,
  EXPENSE_CATEGORY_OPTIONS,
  ITEM_CATEGORY_LABELS,
  duration,
  money,
} from "@/lib/items";
import { useCurrentSpace } from "@/lib/space";

const route = useRoute();
const router = useRouter();
const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const canEdit = computed(() => space.value !== undefined && space.value.role !== "VIEWER");
const id = computed(() => String(route.params.id));

const item = useItem(spaceId, id);
const remove = useDeleteItem(spaceId, id);
const add = useAddExpense(spaceId, id);
const change = useChangeExpense(spaceId, id);
const removeExpense = useDeleteExpense(spaceId, id);
const documents = useDocuments(spaceId, ref({}), 50);

const data = computed(() => item.data.value);
const coverages = useCoverages(
  spaceId,
  computed(() => ({ item: id.value })),
);
const addingCoverage = ref(false);
const costs = computed(() => data.value?.costs);
const currency = computed(() => data.value?.currency ?? "PLN");
const today = new Date().toISOString().slice(0, 10);
const notFound = computed(
  () => item.error.value instanceof ApiProblem && item.error.value.status === 404,
);
const confirming = ref(false);

const method = computed(() => {
  const d = data.value;
  if (!d) return "";
  if (d.depreciation === "STRAIGHT_LINE")
    return `${DEPRECIATION_LABELS.STRAIGHT_LINE} over ${duration(d.lifeMonths ?? 0)}, down to ${money(d.residual, d.currency)}.`;
  if (d.depreciation === "DECLINING_BALANCE")
    return `Loses ${d.ratePercent} % of what is left each year${d.residual ? `, never below ${money(d.residual, d.currency)}` : ""}.`;
  return "Keeps its value: only its expenses count as its cost.";
});

/** The categories with money in them, largest first, as shares of all expenses. */
const shares = computed(() => {
  const list = (costs.value?.byCategory ?? []).filter((s) => s.amount > 0);
  const total = list.reduce((sum, s) => sum + s.amount, 0);
  return list.map((s) => ({ ...s, share: total ? s.amount / total : 0 }));
});

// --- expenses ---

interface ExpenseForm {
  spentOn: string;
  category: ExpenseCategory;
  amount: string;
  description: string;
  documentId: string;
}

const draft = reactive<ExpenseForm>({
  spentOn: today,
  category: "SERVICE",
  amount: "",
  description: "",
  documentId: "",
});
const editingExpense = ref<string | null>(null);
const showForm = ref(false);
const deleting = ref<ExpenseView | null>(null);
/** The dialog closes (and clears `deleting`) before it reports the choice, so the expense is kept apart. */
let toDelete: ExpenseView | null = null;
function askToDelete(expense: ExpenseView): void {
  toDelete = expense;
  deleting.value = expense;
}
const formError = ref("");
const documentOptions = computed(() => [
  { value: "", label: "No document" },
  ...(documents.data.value?.pages[0]?.items ?? []).map((d) => ({ value: d.id, label: d.title })),
]);

function startAdding(): void {
  Object.assign(draft, {
    spentOn: today,
    category: "SERVICE",
    amount: "",
    description: "",
    documentId: "",
  });
  editingExpense.value = null;
  showForm.value = true;
}

function startEditing(expense: ExpenseView): void {
  Object.assign(draft, {
    spentOn: expense.spentOn,
    category: expense.category,
    amount: expense.amount.toFixed(2),
    description: expense.description,
    documentId: expense.document?.id ?? "",
  });
  editingExpense.value = expense.id;
  showForm.value = true;
}

async function saveExpense(): Promise<void> {
  const amount = toAmount(draft.amount);
  if (amount === undefined) {
    formError.value = "Type the amount, like 149,90.";
    return;
  }
  formError.value = "";
  const body = {
    spentOn: draft.spentOn,
    category: draft.category,
    amount: Number(amount),
    description: draft.description.trim(),
    documentId: draft.documentId || undefined,
  };
  if (editingExpense.value) {
    await change.mutateAsync({ expenseId: editingExpense.value, body });
  } else {
    await add.mutateAsync(body);
  }
  showForm.value = false;
}

async function confirmDeleteExpense(): Promise<void> {
  const expense = toDelete;
  toDelete = null;
  deleting.value = null;
  if (expense) await removeExpense.mutateAsync(expense.id);
}

async function destroy(): Promise<void> {
  await remove.mutateAsync();
  await router.replace("/items");
}
</script>

<template>
  <RouterLink
    to="/items"
    class="mb-4 inline-flex items-center gap-1.5 text-sm font-semibold text-muted hover:text-text"
  >
    <ArrowLeft class="size-4" aria-hidden="true" />
    Items
  </RouterLink>

  <EmptyState
    v-if="notFound"
    title="This item is not here"
    body="It may have been deleted, or it belongs to another space."
  />

  <template v-else-if="data && costs">
    <header class="mb-8 flex flex-wrap items-end justify-between gap-4">
      <div class="min-w-0">
        <p class="mb-2 text-sm text-muted">
          {{ ITEM_CATEGORY_LABELS[data.category] }}
          <span v-if="data.disposedOn"
            >(no longer owned since {{ formatIsoDate(data.disposedOn) }})</span
          >
        </p>
        <h1
          class="break-words text-[1.75rem] font-bold leading-tight tracking-[-0.025em] sm:text-[2rem]"
        >
          {{ data.name }}
        </h1>
        <p class="mt-1.5 text-[0.9375rem] text-muted">
          Bought on {{ formatIsoDate(data.purchasedOn) }} for
          <span class="font-mono tabular-nums text-text">{{ money(data.price, currency) }}</span>,
          owned for {{ duration(costs.months) }}.
          <span v-if="data.serialNumber">
            Serial number <span class="font-mono text-text">{{ data.serialNumber }}</span>.</span
          >
        </p>
        <RouterLink
          v-if="data.document"
          :to="`/documents/${data.document.id}`"
          class="mt-3 inline-flex min-h-9 items-center gap-1.5 rounded-full border border-border bg-raised px-3 text-sm hover:border-border-strong"
        >
          <Receipt class="size-4 text-muted" aria-hidden="true" />
          {{ data.document.title }}
        </RouterLink>
      </div>
      <div class="flex flex-wrap gap-3">
        <ExportMenu v-if="spaceId" :space-id="spaceId" :item-ids="[data.id]" />
        <RouterLink
          v-if="canEdit"
          :to="`/items/${data.id}/edit`"
          class="inline-flex h-11 items-center gap-2 rounded-control border border-border-strong px-4 text-[0.9375rem] font-semibold hover:bg-raised"
        >
          <Pencil class="size-[1.125rem]" aria-hidden="true" />
          Change
        </RouterLink>
        <Button v-if="canEdit" variant="danger" @click="confirming = true">
          <Trash2 class="size-[1.125rem]" aria-hidden="true" />
          Delete
        </Button>
      </div>
    </header>

    <section class="grid gap-4 sm:grid-cols-2 xl:grid-cols-4" aria-label="Costs in short">
      <KpiCard
        label="Paid in all"
        :value="money(costs.paid, currency, true)"
        :note="`Purchase ${money(costs.purchase, currency, true)} and ${money(costs.upgrades + costs.care, currency, true)} since.`"
        :icon="Coins"
      />
      <KpiCard
        label="Worth today"
        :value="money(costs.value, currency, true)"
        :note="data.disposedOn ? 'What it was sold for.' : 'After depreciation; an estimate.'"
        :icon="TrendingDown"
      />
      <KpiCard
        label="Cost of owning"
        :value="money(costs.perMonth, currency, true)"
        unit="/ month"
        :note="`Paid minus what it is worth: ${money(costs.costOfOwning, currency, true)} so far.`"
        :icon="CalendarClock"
        highlight
      />
      <KpiCard
        label="Per year"
        :value="money(costs.perYear, currency, true)"
        unit="/ year"
        note="The monthly cost over twelve months."
        :icon="CalendarClock"
      />
    </section>

    <div class="mt-8 grid gap-6 xl:grid-cols-2">
      <section
        class="rounded-panel border border-border bg-surface p-5"
        aria-labelledby="cost-title"
      >
        <h2 id="cost-title" class="text-lg font-bold">What it has cost</h2>
        <p class="mb-3 text-sm text-muted">Purchase, then upgrades, then care and running costs.</p>
        <CostWaterfall
          :purchase="costs.purchase"
          :upgrades="costs.upgrades"
          :care="costs.care"
          :paid="costs.paid"
          :currency="currency"
        />
        <ul v-if="shares.length" class="mt-4 grid gap-2.5" aria-label="Expenses by kind">
          <li v-for="share in shares" :key="share.category" class="grid gap-1">
            <div class="flex items-baseline justify-between gap-3 text-sm">
              <span>{{ EXPENSE_CATEGORY_LABELS[share.category] }}</span>
              <span class="font-mono tabular-nums text-muted"
                >{{ money(share.amount, currency) }} ({{ Math.round(share.share * 100) }} %)</span
              >
            </div>
            <div class="h-1.5 overflow-hidden rounded-full bg-raised">
              <div
                class="h-full rounded-full bg-steel"
                :style="{ width: `${Math.max(2, share.share * 100)}%` }"
              />
            </div>
          </li>
        </ul>
      </section>

      <section
        class="rounded-panel border border-border bg-surface p-5"
        aria-labelledby="value-title"
      >
        <h2 id="value-title" class="text-lg font-bold">Value over time</h2>
        <p class="mb-3 text-sm text-muted">{{ method }}</p>
        <ValueCurve
          :points="costs.curve"
          :today="data.disposedOn ?? today"
          :value="costs.value"
          :currency="currency"
        />
      </section>
    </div>

    <section class="mt-8" aria-labelledby="coverages-title">
      <div class="mb-3 flex flex-wrap items-center justify-between gap-3">
        <h2 id="coverages-title" class="text-lg font-bold">Warranties and dates</h2>
        <Button
          v-if="canEdit && !addingCoverage"
          variant="secondary"
          @click="addingCoverage = true"
        >
          <Plus class="size-[1.125rem]" aria-hidden="true" />
          Add a warranty or date
        </Button>
      </div>
      <CoverageForm
        v-if="addingCoverage && spaceId"
        class="mb-4"
        :space-id="spaceId"
        :item-id="id"
        :item-name="data.name"
        @saved="addingCoverage = false"
        @cancel="addingCoverage = false"
      />
      <ul
        v-if="coverages.data.value?.coverages.length"
        class="divide-y divide-border rounded-panel border border-border bg-surface"
      >
        <li v-for="coverage in coverages.data.value.coverages" :key="coverage.id" class="p-4">
          <CoverageRow :coverage="coverage" />
        </li>
      </ul>
      <p
        v-else-if="!addingCoverage"
        class="rounded-panel border border-dashed border-border p-5 text-sm text-muted"
      >
        No warranty, insurance or inspection yet. Add one to be reminded before it ends.
      </p>
    </section>

    <section class="mt-8" aria-labelledby="expenses-title">
      <div class="mb-3 flex flex-wrap items-center justify-between gap-3">
        <h2 id="expenses-title" class="text-lg font-bold">Expenses</h2>
        <Button v-if="canEdit && !showForm" variant="secondary" @click="startAdding">
          <Plus class="size-[1.125rem]" aria-hidden="true" />
          Add an expense
        </Button>
      </div>

      <form
        v-if="showForm"
        class="mb-4 grid gap-4 rounded-panel border border-border bg-surface p-5 sm:grid-cols-2 lg:grid-cols-3"
        :aria-label="editingExpense ? 'Change the expense' : 'New expense'"
        @submit.prevent="saveExpense"
      >
        <div class="sm:col-span-2 lg:col-span-3">
          <TextField v-model="draft.description" label="What for" :maxlength="200" />
        </div>
        <TextField v-model="draft.spentOn" label="Paid on" type="date" />
        <SelectField v-model="draft.category" label="Kind" :options="EXPENSE_CATEGORY_OPTIONS" />
        <TextField
          v-model="draft.amount"
          :label="`Amount in ${currency}`"
          hint="Like 149,90"
          :maxlength="20"
        />
        <div class="sm:col-span-2 lg:col-span-3">
          <SelectField
            v-model="draft.documentId"
            label="Receipt or invoice"
            :options="documentOptions"
          />
        </div>
        <FormError
          v-if="formError || add.isError.value || change.isError.value"
          class="sm:col-span-2 lg:col-span-3"
          :message="formError || problemMessage(add.error.value ?? change.error.value)"
        />
        <div class="flex flex-wrap gap-3 sm:col-span-2 lg:col-span-3">
          <Button type="submit" :busy="add.isPending.value || change.isPending.value">
            {{ editingExpense ? "Save the expense" : "Add the expense" }}
          </Button>
          <Button variant="secondary" @click="showForm = false">Cancel</Button>
        </div>
      </form>

      <p v-if="!data.expenses.length && !showForm" class="text-[0.9375rem] text-muted">
        No expenses yet. Add services, parts, insurance or fuel, and they count in the cost of
        owning.
      </p>
      <ul
        v-else-if="data.expenses.length"
        class="divide-y divide-border overflow-hidden rounded-panel border border-border bg-surface"
      >
        <li
          v-for="expense in data.expenses"
          :key="expense.id"
          class="flex flex-wrap items-center gap-x-4 gap-y-1 px-4 py-3"
        >
          <div class="min-w-0 flex-1">
            <p class="font-semibold">{{ expense.description }}</p>
            <p class="flex flex-wrap items-center gap-x-2 text-sm text-muted">
              <time :datetime="expense.spentOn">{{ formatIsoDate(expense.spentOn) }}</time>
              <span>{{ EXPENSE_CATEGORY_LABELS[expense.category] }}</span>
              <RouterLink
                v-if="expense.document"
                :to="`/documents/${expense.document.id}`"
                class="inline-flex items-center gap-1 text-primary underline-offset-4 hover:underline"
              >
                <FileText class="size-3.5" aria-hidden="true" />
                {{ expense.document.title }}
              </RouterLink>
            </p>
          </div>
          <span class="font-mono font-semibold tabular-nums">{{
            money(expense.amount, currency)
          }}</span>
          <div v-if="canEdit" class="flex gap-1">
            <button
              type="button"
              class="grid size-10 place-items-center rounded-control text-muted hover:bg-raised hover:text-text"
              :aria-label="`Change ${expense.description}`"
              @click="startEditing(expense)"
            >
              <Pencil class="size-4" aria-hidden="true" />
            </button>
            <button
              type="button"
              class="grid size-10 place-items-center rounded-control text-muted hover:bg-raised hover:text-danger"
              :aria-label="`Delete ${expense.description}`"
              @click="askToDelete(expense)"
            >
              <Trash2 class="size-4" aria-hidden="true" />
            </button>
          </div>
        </li>
      </ul>
    </section>

    <section v-if="data.notes" class="mt-8" aria-labelledby="notes-title">
      <h2 id="notes-title" class="mb-2 text-lg font-bold">Notes</h2>
      <p class="max-w-prose whitespace-pre-wrap text-[0.9375rem]">{{ data.notes }}</p>
    </section>

    <ConfirmDialog
      v-model:open="confirming"
      title="Delete this item?"
      description="The item and its expenses are deleted. Linked receipts and documents stay."
      action="Delete item"
      @confirm="destroy"
    />
    <ConfirmDialog
      :open="deleting !== null"
      title="Delete this expense?"
      :description="`“${deleting?.description ?? ''}” no longer counts in the item's costs.`"
      action="Delete expense"
      @update:open="
        (open: boolean) => {
          if (!open) deleting = null;
        }
      "
      @confirm="confirmDeleteExpense"
    />
  </template>
</template>
