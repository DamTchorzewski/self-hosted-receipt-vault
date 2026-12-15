<script setup lang="ts">
/**
 * Adding or changing an item. A new one can start from a confirmed receipt (`?document=&name=&price=&date=…`), and
 * each kind of item suggests how it loses value; everything stays editable.
 */
import { ArrowLeft } from "lucide-vue-next";
import { computed, reactive, ref, watch } from "vue";
import { RouterLink, useRoute, useRouter } from "vue-router";
import { useMe } from "@/api/account";
import { problemMessage } from "@/api/client";
import { useDocuments } from "@/api/documents";
import {
  useChangeItem,
  useCreateItem,
  useItem,
  type DepreciationMethod,
  type ItemCategory,
  type ItemInput,
} from "@/api/items";
import PageHeader from "@/components/PageHeader.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import SelectField from "@/components/ui/SelectField.vue";
import TextField from "@/components/ui/TextField.vue";
import { toAmount } from "@/lib/extraction";
import {
  DEPRECIATION_LABELS,
  DEPRECIATION_SUGGESTIONS,
  ITEM_CATEGORY_OPTIONS,
  money,
} from "@/lib/items";
import { useCurrentSpace } from "@/lib/space";

const route = useRoute();
const router = useRouter();
const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const id = computed(() => (route.params.id ? String(route.params.id) : ""));
const editing = computed(() => id.value !== "");

const existing = useItem(spaceId, id);
const create = useCreateItem(spaceId);
const change = useChangeItem(spaceId, id);
const documents = useDocuments(spaceId, ref({}), 50);

const query = (name: string) => (typeof route.query[name] === "string" ? route.query[name] : "");

interface ItemForm {
  name: string;
  category: ItemCategory;
  purchasedOn: string;
  price: string;
  currency: string;
  documentId: string;
  serialNumber: string;
  notes: string;
  depreciation: DepreciationMethod;
  lifeMonths: string;
  ratePercent: string;
  residual: string;
  gone: boolean;
  disposedOn: string;
  salePrice: string;
}

const form = reactive<ItemForm>({
  name: query("name"),
  category: "ELECTRONICS",
  purchasedOn: query("date") || new Date().toISOString().slice(0, 10),
  price: query("price"),
  currency: query("currency"),
  documentId: query("document"),
  serialNumber: query("serial"),
  notes: "",
  depreciation: "STRAIGHT_LINE",
  lifeMonths: "36",
  ratePercent: "15",
  residual: "",
  gone: false,
  disposedOn: "",
  salePrice: "",
});
/** Until the owner touches the depreciation, choosing a kind of item fills it in. */
const depreciationTouched = ref(false);

function suggest(category: ItemCategory): void {
  if (depreciationTouched.value) return;
  const suggestion = DEPRECIATION_SUGGESTIONS[category];
  form.depreciation = suggestion.depreciation;
  if (suggestion.lifeMonths) form.lifeMonths = String(suggestion.lifeMonths);
  if (suggestion.ratePercent) form.ratePercent = String(suggestion.ratePercent);
  const price = Number(toAmount(form.price) ?? 0);
  form.residual = price ? (price * suggestion.residualShare).toFixed(2) : "";
}

watch(() => form.category, suggest);
watch(
  () => form.price,
  () => {
    if (!depreciationTouched.value) suggest(form.category);
  },
);
suggest(form.category);

watch(
  () => existing.data.value,
  (item) => {
    if (!item) return;
    depreciationTouched.value = true;
    Object.assign(form, {
      name: item.name,
      category: item.category,
      purchasedOn: item.purchasedOn,
      price: item.price.toFixed(2),
      currency: item.currency,
      documentId: item.document?.id ?? "",
      serialNumber: item.serialNumber ?? "",
      notes: item.notes ?? "",
      depreciation: item.depreciation,
      lifeMonths: String(item.lifeMonths ?? 36),
      ratePercent: String(item.ratePercent ?? 15),
      residual: item.residual ? item.residual.toFixed(2) : "",
      gone: item.disposedOn !== undefined,
      disposedOn: item.disposedOn ?? "",
      salePrice: item.salePrice?.toFixed(2) ?? "",
    });
  },
  { immediate: true },
);

const currency = computed(() => form.currency || space.value?.currency || "PLN");
const documentOptions = computed(() => [
  { value: "", label: "No document" },
  ...(documents.data.value?.pages[0]?.items ?? []).map((d) => ({ value: d.id, label: d.title })),
]);
const methodOptions = (Object.keys(DEPRECIATION_LABELS) as DepreciationMethod[]).map((value) => ({
  value,
  label: DEPRECIATION_LABELS[value],
}));

/** In words, what the chosen depreciation does with this price. */
const preview = computed(() => {
  const price = Number(toAmount(form.price) ?? 0);
  const residual = Number(toAmount(form.residual) ?? 0);
  if (!price) return "";
  if (form.depreciation === "NONE") return `Stays worth ${money(price, currency.value)}.`;
  if (form.depreciation === "STRAIGHT_LINE") {
    const months = Number.parseInt(form.lifeMonths, 10);
    if (!months) return "";
    const each = (price - Math.min(residual, price)) / months;
    return `Loses ${money(each, currency.value)} a month for ${months} months, then stays at ${money(Math.min(residual, price), currency.value)}.`;
  }
  const rate = Number(form.ratePercent.replace(",", "."));
  if (!rate) return "";
  const year = price * (1 - rate / 100);
  return `Worth ${money(Math.max(year, residual), currency.value)} after a year, ${money(Math.max(year * (1 - rate / 100), residual), currency.value)} after two.`;
});

const busy = computed(() => create.isPending.value || change.isPending.value);
const error = computed(() => create.error.value ?? change.error.value);
const localError = ref("");

function body(): ItemInput | null {
  const price = toAmount(form.price);
  if (price === undefined) {
    localError.value = "Type the price, like 1249,00.";
    return null;
  }
  localError.value = "";
  const method = form.depreciation;
  return {
    name: form.name.trim(),
    category: form.category,
    purchasedOn: form.purchasedOn,
    price: Number(price),
    currency: currency.value,
    documentId: form.documentId || undefined,
    serialNumber: form.serialNumber.trim() || undefined,
    notes: form.notes.trim() || undefined,
    depreciation: method,
    lifeMonths: method === "STRAIGHT_LINE" ? Number.parseInt(form.lifeMonths, 10) : undefined,
    ratePercent:
      method === "DECLINING_BALANCE" ? Number(form.ratePercent.replace(",", ".")) : undefined,
    residual: method === "NONE" ? undefined : Number(toAmount(form.residual) ?? 0),
    disposedOn: form.gone && form.disposedOn ? form.disposedOn : undefined,
    salePrice: form.gone && form.disposedOn ? Number(toAmount(form.salePrice) ?? 0) : undefined,
  };
}

async function save(): Promise<void> {
  const input = body();
  if (!input) return;
  const item = editing.value ? await change.mutateAsync(input) : await create.mutateAsync(input);
  await router.push(`/items/${item.id}`);
}

const inputClass =
  "min-h-11 w-full rounded-control border border-border-strong bg-surface px-3 text-[0.9375rem] text-text focus-visible:border-primary";
</script>

<template>
  <RouterLink
    :to="editing ? `/items/${id}` : '/items'"
    class="mb-4 inline-flex items-center gap-1.5 text-sm font-semibold text-muted hover:text-text"
  >
    <ArrowLeft class="size-4" aria-hidden="true" />
    {{ editing ? "Back to the item" : "Items" }}
  </RouterLink>
  <PageHeader
    :title="editing ? 'Change the item' : 'Add an item'"
    lead="What you bought, when and for how much, and how it loses value. Expenses come on the item's page."
  />

  <form class="grid max-w-3xl gap-8" aria-label="Item" @submit.prevent="save">
    <fieldset
      class="grid gap-5 rounded-panel border border-border bg-surface p-5 items-start sm:grid-cols-2"
    >
      <legend class="px-1 text-lg font-bold">The purchase</legend>
      <div class="sm:col-span-2">
        <TextField v-model="form.name" label="Name" :maxlength="200" />
      </div>
      <SelectField v-model="form.category" label="Kind" :options="ITEM_CATEGORY_OPTIONS" />
      <TextField v-model="form.purchasedOn" label="Bought on" type="date" />
      <TextField v-model="form.price" label="Price" hint="Like 1249,00" :maxlength="20" />
      <TextField
        v-model="form.currency"
        label="Currency"
        :hint="`Three letters; empty means ${space?.currency ?? 'the space’s currency'}.`"
        :required="false"
        :maxlength="3"
      />
      <TextField
        v-model="form.serialNumber"
        label="Serial number"
        :required="false"
        :maxlength="80"
      />
      <SelectField
        v-model="form.documentId"
        label="Receipt or invoice"
        :options="documentOptions"
      />
    </fieldset>

    <fieldset
      class="grid gap-5 rounded-panel border border-border bg-surface p-5 items-start sm:grid-cols-2"
      @change="depreciationTouched = true"
    >
      <legend class="px-1 text-lg font-bold">How it loses value</legend>
      <div class="sm:col-span-2">
        <SelectField v-model="form.depreciation" label="Method" :options="methodOptions" />
      </div>
      <TextField
        v-if="form.depreciation === 'STRAIGHT_LINE'"
        v-model="form.lifeMonths"
        label="Months of use"
        type="number"
        :maxlength="3"
      />
      <TextField
        v-if="form.depreciation === 'DECLINING_BALANCE'"
        v-model="form.ratePercent"
        label="Lost each year, in %"
        type="number"
        :maxlength="6"
      />
      <TextField
        v-if="form.depreciation !== 'NONE'"
        v-model="form.residual"
        label="Worth at least"
        hint="What it will still fetch at the end; 0 if nothing."
        :required="false"
        :maxlength="20"
      />
      <p v-if="preview" class="text-[0.9375rem] text-muted sm:col-span-2" aria-live="polite">
        {{ preview }}
      </p>
    </fieldset>

    <fieldset
      class="grid gap-5 rounded-panel border border-border bg-surface p-5 items-start sm:grid-cols-2"
    >
      <legend class="px-1 text-lg font-bold">Notes and leaving</legend>
      <div class="grid gap-1.5 sm:col-span-2">
        <label for="item-notes" class="text-sm font-semibold">Notes</label>
        <textarea
          id="item-notes"
          v-model="form.notes"
          rows="3"
          maxlength="2000"
          :class="inputClass"
          class="py-2"
        />
      </div>
      <label class="flex min-h-11 items-center gap-3 sm:col-span-2">
        <input v-model="form.gone" type="checkbox" class="size-5 accent-[var(--color-primary)]" />
        <span class="text-[0.9375rem]">I sold it or no longer have it</span>
      </label>
      <template v-if="form.gone">
        <TextField v-model="form.disposedOn" label="Since" type="date" />
        <TextField
          v-model="form.salePrice"
          label="Sold for"
          hint="0 if it was thrown away."
          :required="false"
          :maxlength="20"
        />
      </template>
    </fieldset>

    <FormError v-if="localError || error" :message="localError || problemMessage(error)" />
    <div class="flex flex-wrap gap-3">
      <Button type="submit" :busy="busy" :disabled="!form.name.trim()">
        {{ editing ? "Save changes" : "Add the item" }}
      </Button>
      <RouterLink
        :to="editing ? `/items/${id}` : '/items'"
        class="inline-flex h-11 items-center rounded-control border border-border-strong px-4 text-[0.9375rem] font-semibold hover:bg-raised"
        >Cancel</RouterLink
      >
    </div>
  </form>
</template>
