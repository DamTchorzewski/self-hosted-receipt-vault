<script setup lang="ts">
/**
 * The receipt review (DESIGN.md): the details read from a document as tiles, each with its confidence and why, the
 * bought lines, and Confirm / Edit. A correction is kept and used for the next documents of the space.
 */
import { CircleCheck, Info, PackagePlus, Pencil, Plus, RotateCw, Trash2 } from "lucide-vue-next";
import { computed, reactive, ref, toRef, watch } from "vue";
import { RouterLink } from "vue-router";
import { ApiProblem, problemMessage } from "@/api/client";
import {
  useConfirmExtraction,
  useExtraction,
  useReadExtractionAgain,
  type ConfirmationInput,
  type ExtractionView,
  type Finding,
} from "@/api/extraction";
import ConfirmDialog from "@/components/ConfirmDialog.vue";
import ConfidenceBadge from "@/components/extraction/ConfidenceBadge.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import TextField from "@/components/ui/TextField.vue";
import {
  FIELD_LABELS,
  formatIsoDate,
  formatMoney,
  formatMonths,
  toAmount,
  type FieldName,
} from "@/lib/extraction";

const props = defineProps<{
  spaceId: string | undefined;
  documentId: string;
  /** The document is being read, or was read a moment ago: its details may still come. */
  waiting: boolean;
  canEdit: boolean;
}>();

const emit = defineEmits<{ confirmed: [] }>();

const spaceId = toRef(props, "spaceId");
const documentId = toRef(props, "documentId");
/** The details that were shown when a member asked to read them again; undefined when nobody asked. */
const readingAgainFrom = ref<string | null>();
const stillAgain = (current: ExtractionView | undefined) =>
  readingAgainFrom.value !== undefined && (current?.extractedAt ?? null) === readingAgainFrom.value;
const extraction = useExtraction(
  spaceId,
  documentId,
  (current) => stillAgain(current) || (props.waiting && current === undefined),
);
const confirm = useConfirmExtraction(spaceId, documentId);
const again = useReadExtractionAgain(spaceId, documentId);

const view = computed<ExtractionView | undefined>(() => extraction.data.value);
const readingAgain = computed(() => stillAgain(view.value));
const poll = computed(() => readingAgain.value || (props.waiting && view.value === undefined));
const notRead = computed(
  () =>
    view.value === undefined &&
    (extraction.isPending.value ||
      (extraction.error.value instanceof ApiProblem && extraction.error.value.status === 404)),
);
const fields = computed(() => view.value?.fields);
const editing = ref(false);
const askingAgain = ref(false);

const LARGE: FieldName[] = ["vendor", "date", "total", "product", "warrantyMonths"];
const SMALL: FieldName[] = ["taxId", "number", "vat", "serialNumber"];

function finding(name: FieldName): Finding | undefined {
  return fields.value?.[name] ?? undefined;
}

function shown(name: FieldName): string {
  const value = finding(name)?.value;
  if (!value) return "";
  const currency = fields.value?.currency?.value;
  switch (name) {
    case "total":
    case "vat":
      return formatMoney(value, currency);
    case "date":
      return formatIsoDate(value);
    case "warrantyMonths":
      return formatMonths(value);
    default:
      return value;
  }
}

const lines = computed(() => fields.value?.lines.items ?? []);

/** A new item filled in from these details: the item bought (or the only line), its price, date and receipt. */
const newItemLink = computed(() => {
  const f = fields.value;
  const only = lines.value.length === 1 ? lines.value[0] : undefined;
  const query: Record<string, string> = { document: props.documentId };
  const name = f?.product?.value ?? only?.name;
  const price = only?.amount ?? f?.total?.value;
  if (name) query.name = name;
  if (price) query.price = price;
  if (f?.date?.value) query.date = f.date.value;
  if (f?.currency?.value) query.currency = f.currency.value;
  if (f?.serialNumber?.value) query.serial = f.serialNumber.value;
  return { path: "/items/new", query };
});
const linesSum = computed(() =>
  lines.value.reduce((sum, line) => sum + (line.amount ? Number(line.amount) : 0), 0),
);
const method = computed(() => {
  if (!view.value) return "";
  return view.value.method === "RULES_AND_AI"
    ? `Read by the rules and the local AI (${view.value.model ?? "model"})`
    : "Read by the rules";
});

// --- editing ---

interface LineDraft {
  name: string;
  quantity: string;
  unitPrice: string;
  amount: string;
}

const draft = reactive({
  vendor: "",
  date: "",
  total: "",
  currency: "",
  product: "",
  warrantyMonths: "",
  taxId: "",
  number: "",
  vat: "",
  serialNumber: "",
  lines: [] as LineDraft[],
});

function fill(): void {
  const f = fields.value;
  draft.vendor = f?.vendor?.value ?? "";
  draft.date = f?.date?.value ?? "";
  draft.total = f?.total?.value ?? "";
  draft.currency = f?.currency?.value ?? "";
  draft.product = f?.product?.value ?? "";
  draft.warrantyMonths = f?.warrantyMonths?.value ?? "";
  draft.taxId = f?.taxId?.value ?? "";
  draft.number = f?.number?.value ?? "";
  draft.vat = f?.vat?.value ?? "";
  draft.serialNumber = f?.serialNumber?.value ?? "";
  draft.lines = (f?.lines.items ?? []).map((line) => ({
    name: line.name,
    quantity: line.quantity ?? "",
    unitPrice: line.unitPrice ?? "",
    amount: line.amount ?? "",
  }));
}

watch(view, () => {
  if (!editing.value) fill();
});

function startEditing(): void {
  fill();
  editing.value = true;
}

const optional = (text: string) => (text.trim() === "" ? undefined : text.trim());

function input(): ConfirmationInput {
  const months = Number.parseInt(draft.warrantyMonths, 10);
  return {
    vendor: optional(draft.vendor),
    date: optional(draft.date),
    total: toAmount(draft.total),
    currency: optional(draft.currency)?.toUpperCase(),
    product: optional(draft.product),
    warrantyMonths: Number.isFinite(months) && months > 0 ? months : undefined,
    taxId: optional(draft.taxId),
    number: optional(draft.number),
    vat: toAmount(draft.vat),
    serialNumber: optional(draft.serialNumber),
    lines: draft.lines
      .filter((line) => line.name.trim() !== "")
      .map((line) => ({
        name: line.name.trim(),
        quantity: optional(line.quantity.replace(",", ".")),
        unitPrice: toAmount(line.unitPrice),
        amount: toAmount(line.amount),
      })),
  };
}

async function save(): Promise<void> {
  await confirm.mutateAsync(input());
  editing.value = false;
  emit("confirmed");
}

async function confirmAsRead(): Promise<void> {
  fill();
  await confirm.mutateAsync(input());
  emit("confirmed");
}

function addLine(): void {
  draft.lines.push({ name: "", quantity: "1", unitPrice: "", amount: "" });
}

async function readAgain(): Promise<void> {
  askingAgain.value = false;
  editing.value = false;
  readingAgainFrom.value = view.value?.extractedAt ?? null;
  await again.mutateAsync().catch((error: unknown) => {
    readingAgainFrom.value = undefined;
    throw error;
  });
}
</script>

<template>
  <section class="mb-8" aria-labelledby="details-title">
    <div class="mb-3 flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
      <div class="flex items-center gap-3">
        <h2 id="details-title" class="text-lg font-bold">Details</h2>
        <span
          v-if="view?.status === 'CONFIRMED'"
          class="inline-flex items-center gap-1 rounded-full border border-success/50 px-2 py-0.5 text-xs font-semibold text-success"
        >
          <CircleCheck class="size-3.5" aria-hidden="true" />
          Confirmed
        </span>
        <span
          v-else-if="view?.status === 'TO_REVIEW'"
          class="rounded-full border border-primary/60 px-2 py-0.5 text-xs font-semibold text-primary"
        >
          To review
        </span>
      </div>
      <p v-if="view && view.status !== 'FAILED'" class="text-sm text-muted">{{ method }}</p>
    </div>

    <!-- Not read yet, or being read again -->
    <div v-if="notRead || readingAgain" role="status" aria-live="polite">
      <p class="mb-3 text-[0.9375rem] text-muted">
        {{
          poll ? "Reading the shop, date and total…" : "The details of this document were not read."
        }}
      </p>
      <div v-if="poll" class="grid gap-3 sm:grid-cols-2 xl:grid-cols-3" aria-hidden="true">
        <div
          v-for="n in 5"
          :key="n"
          class="h-24 rounded-panel border border-border bg-surface motion-safe:animate-pulse"
        />
      </div>
      <Button
        v-else-if="canEdit"
        variant="secondary"
        :busy="again.isPending.value"
        @click="readAgain"
      >
        <RotateCw class="size-[1.125rem]" aria-hidden="true" />
        Read the details
      </Button>
    </div>

    <!-- Failed -->
    <div
      v-else-if="view?.status === 'FAILED' && !editing"
      class="rounded-panel border border-danger/60 bg-danger-wash p-4"
      role="status"
    >
      <p class="font-semibold">The details could not be read.</p>
      <p class="mt-1 text-[0.9375rem] text-muted">{{ view.note }}</p>
      <div v-if="canEdit" class="mt-3 flex flex-wrap gap-3">
        <Button variant="secondary" :busy="again.isPending.value" @click="readAgain">
          <RotateCw class="size-[1.125rem]" aria-hidden="true" />
          Read the details again
        </Button>
        <Button variant="quiet" @click="startEditing">
          <Pencil class="size-[1.125rem]" aria-hidden="true" />
          Fill them in
        </Button>
      </div>
    </div>

    <!-- Editing -->
    <form
      v-if="editing && !readingAgain"
      class="grid gap-5 rounded-panel border border-border bg-surface p-5"
      aria-label="Edit the details"
      @submit.prevent="save"
    >
      <div class="grid gap-4 sm:grid-cols-2">
        <TextField v-model="draft.vendor" :label="FIELD_LABELS.vendor" :required="false" />
        <TextField v-model="draft.date" :label="FIELD_LABELS.date" type="date" :required="false" />
        <TextField
          v-model="draft.total"
          :label="FIELD_LABELS.total"
          :required="false"
          :maxlength="20"
        />
        <TextField
          v-model="draft.currency"
          :label="FIELD_LABELS.currency"
          hint="Three letters, like PLN or EUR."
          :required="false"
          :maxlength="3"
        />
        <TextField v-model="draft.product" :label="FIELD_LABELS.product" :required="false" />
        <TextField
          v-model="draft.warrantyMonths"
          :label="`${FIELD_LABELS.warrantyMonths} in months`"
          type="number"
          :required="false"
          :maxlength="3"
        />
        <TextField
          v-model="draft.taxId"
          :label="FIELD_LABELS.taxId"
          :required="false"
          :maxlength="40"
        />
        <TextField
          v-model="draft.number"
          :label="FIELD_LABELS.number"
          :required="false"
          :maxlength="80"
        />
        <TextField
          v-model="draft.vat"
          :label="FIELD_LABELS.vat"
          :required="false"
          :maxlength="20"
        />
        <TextField
          v-model="draft.serialNumber"
          :label="FIELD_LABELS.serialNumber"
          :required="false"
          :maxlength="80"
        />
      </div>

      <fieldset class="grid gap-3">
        <legend class="mb-1 text-sm font-semibold">Lines</legend>
        <div
          v-for="(line, index) in draft.lines"
          :key="index"
          class="grid grid-cols-[minmax(0,1fr)_4.5rem_6.5rem_auto] items-end gap-2 sm:grid-cols-[minmax(0,1fr)_4.5rem_6.5rem_6.5rem_auto]"
        >
          <label class="grid gap-1 text-xs text-muted">
            Name
            <input
              v-model="line.name"
              class="min-h-11 w-full rounded-control border border-border-strong bg-surface px-3 text-[0.9375rem] text-text focus-visible:border-primary"
              maxlength="200"
            />
          </label>
          <label class="grid gap-1 text-xs text-muted">
            Qty
            <input
              v-model="line.quantity"
              inputmode="decimal"
              class="min-h-11 w-full rounded-control border border-border-strong bg-surface px-2 font-mono text-[0.9375rem] text-text focus-visible:border-primary"
              maxlength="12"
            />
          </label>
          <label class="hidden gap-1 text-xs text-muted sm:grid">
            Price
            <input
              v-model="line.unitPrice"
              inputmode="decimal"
              class="min-h-11 w-full rounded-control border border-border-strong bg-surface px-2 font-mono text-[0.9375rem] text-text focus-visible:border-primary"
              maxlength="20"
            />
          </label>
          <label class="grid gap-1 text-xs text-muted">
            Amount
            <input
              v-model="line.amount"
              inputmode="decimal"
              class="min-h-11 w-full rounded-control border border-border-strong bg-surface px-2 font-mono text-[0.9375rem] text-text focus-visible:border-primary"
              maxlength="20"
            />
          </label>
          <button
            type="button"
            class="grid size-11 place-items-center rounded-control text-muted hover:bg-raised hover:text-danger"
            :aria-label="`Remove the line ${line.name || index + 1}`"
            @click="draft.lines.splice(index, 1)"
          >
            <Trash2 class="size-[1.125rem]" aria-hidden="true" />
          </button>
        </div>
        <div>
          <Button variant="quiet" @click="addLine">
            <Plus class="size-[1.125rem]" aria-hidden="true" />
            Add a line
          </Button>
        </div>
      </fieldset>

      <FormError v-if="confirm.isError.value" :message="problemMessage(confirm.error.value)" />
      <div class="flex flex-wrap gap-3">
        <Button type="submit" :busy="confirm.isPending.value">Save and confirm</Button>
        <Button variant="secondary" @click="editing = false">Cancel</Button>
      </div>
    </form>

    <!-- Read -->
    <div v-else-if="view && view.status !== 'FAILED' && fields && !readingAgain">
      <p
        v-if="view.note"
        class="mb-3 flex items-start gap-2 text-[0.9375rem] text-muted"
        role="note"
      >
        <Info class="mt-0.5 size-4 shrink-0" aria-hidden="true" />
        {{ view.note }}
      </p>

      <ul class="grid grid-cols-2 gap-3 xl:grid-cols-3" aria-label="The main details">
        <li
          v-for="name in LARGE"
          :key="name"
          class="flex min-h-24 flex-col justify-between gap-2 rounded-panel border border-border bg-surface p-4"
          :class="{
            'col-span-2 xl:col-span-1': name === 'vendor',
            'col-span-2 sm:col-span-1': name === 'product',
          }"
        >
          <div class="flex items-start justify-between gap-2">
            <span class="text-sm text-muted">{{ FIELD_LABELS[name] }}</span>
            <ConfidenceBadge
              v-if="finding(name)"
              :confidence="finding(name)!.confidence"
              :reason="finding(name)!.reason"
              :source="finding(name)!.source"
            />
          </div>
          <p
            v-if="finding(name)"
            class="break-words font-semibold"
            :class="
              name === 'total'
                ? 'font-mono text-xl tabular-nums tracking-tight sm:text-2xl'
                : 'text-[1.0625rem]'
            "
          >
            {{ shown(name) }}
          </p>
          <p v-else class="text-[0.9375rem] text-muted">Not found</p>
        </li>
      </ul>

      <dl
        class="mt-3 grid gap-x-6 rounded-panel border border-border bg-surface px-4 py-1 sm:grid-cols-2"
      >
        <div
          v-for="name in SMALL"
          :key="name"
          class="flex min-h-12 items-center justify-between gap-3 border-b border-border py-2 last:border-b-0 sm:[&:nth-last-child(2)]:border-b-0"
        >
          <dt class="text-sm text-muted">{{ FIELD_LABELS[name] }}</dt>
          <dd class="flex min-w-0 items-center gap-2">
            <span v-if="finding(name)" class="truncate font-mono text-[0.9375rem] tabular-nums">
              {{ shown(name) }}
            </span>
            <span v-else class="text-sm text-muted">Not found</span>
            <ConfidenceBadge
              v-if="finding(name)"
              :confidence="finding(name)!.confidence"
              :reason="finding(name)!.reason"
              :source="finding(name)!.source"
            />
          </dd>
        </div>
      </dl>

      <div v-if="lines.length" class="mt-6">
        <div class="mb-2 flex items-center justify-between gap-3">
          <h3 class="font-semibold">Lines</h3>
          <ConfidenceBadge
            :confidence="fields.lines.confidence"
            :reason="fields.lines.reason"
            :source="fields.lines.source"
          />
        </div>
        <div class="overflow-x-auto rounded-panel border border-border bg-surface">
          <table class="w-full text-[0.9375rem]">
            <thead class="text-left text-sm text-muted">
              <tr class="border-b border-border">
                <th scope="col" class="px-4 py-2 font-semibold">Name</th>
                <th scope="col" class="px-3 py-2 text-right font-semibold">Qty</th>
                <th scope="col" class="hidden px-3 py-2 text-right font-semibold sm:table-cell">
                  Price
                </th>
                <th scope="col" class="px-4 py-2 text-right font-semibold">Amount</th>
              </tr>
            </thead>
            <tbody>
              <tr
                v-for="(line, index) in lines"
                :key="index"
                class="border-b border-border last:border-b-0"
              >
                <td class="px-4 py-2.5">{{ line.name }}</td>
                <td class="px-3 py-2.5 text-right font-mono tabular-nums">{{ line.quantity }}</td>
                <td class="hidden px-3 py-2.5 text-right font-mono tabular-nums sm:table-cell">
                  {{ formatMoney(line.unitPrice) }}
                </td>
                <td class="px-4 py-2.5 text-right font-mono tabular-nums">
                  {{ formatMoney(line.amount) }}
                </td>
              </tr>
            </tbody>
            <tfoot>
              <tr class="border-t border-border-strong">
                <th
                  scope="row"
                  colspan="2"
                  class="px-4 py-2 text-left text-sm font-semibold sm:hidden"
                >
                  Sum of the lines
                </th>
                <th
                  scope="row"
                  colspan="3"
                  class="hidden px-4 py-2 text-left text-sm font-semibold sm:table-cell"
                >
                  Sum of the lines
                </th>
                <td class="px-4 py-2 text-right font-mono font-semibold tabular-nums">
                  {{ formatMoney(linesSum, fields.currency?.value) }}
                </td>
              </tr>
            </tfoot>
          </table>
        </div>
      </div>

      <FormError
        v-if="confirm.isError.value"
        class="mt-4"
        :message="problemMessage(confirm.error.value)"
      />
      <div v-if="canEdit" class="mt-5 flex flex-wrap gap-3">
        <Button
          v-if="view.status === 'TO_REVIEW'"
          class="max-lg:hidden"
          :busy="confirm.isPending.value"
          @click="confirmAsRead"
        >
          <CircleCheck class="size-[1.125rem]" aria-hidden="true" />
          Confirm details
        </Button>
        <RouterLink
          v-if="view.status === 'CONFIRMED'"
          :to="newItemLink"
          class="inline-flex h-11 items-center gap-2 rounded-control bg-primary px-4 text-[0.9375rem] font-semibold text-on-primary transition-[filter] duration-150 hover:brightness-110"
        >
          <PackagePlus class="size-[1.125rem]" aria-hidden="true" />
          Add as an item
        </RouterLink>
        <Button variant="secondary" @click="startEditing">
          <Pencil class="size-[1.125rem]" aria-hidden="true" />
          Edit details
        </Button>
        <Button variant="quiet" :busy="again.isPending.value" @click="askingAgain = true">
          <RotateCw class="size-[1.125rem]" aria-hidden="true" />
          Read again
        </Button>
      </div>
      <!-- Phone: confirming stays at hand above the tab bar, as "Save to vault" in the phone concept. -->
      <div
        v-if="canEdit && view.status === 'TO_REVIEW'"
        class="fixed inset-x-0 z-30 border-t border-border bg-bg/95 px-4 py-3 backdrop-blur lg:hidden"
        style="bottom: calc(env(safe-area-inset-bottom) + 4rem)"
      >
        <Button
          class="w-full justify-center"
          :busy="confirm.isPending.value"
          @click="confirmAsRead"
        >
          <CircleCheck class="size-[1.125rem]" aria-hidden="true" />
          Confirm details
        </Button>
      </div>
    </div>

    <ConfirmDialog
      v-model:open="askingAgain"
      title="Read the details again?"
      :description="
        view?.status === 'CONFIRMED'
          ? 'The details you confirmed will be replaced by what is read now.'
          : 'The details will be read from the document again.'
      "
      action="Read again"
      @confirm="readAgain"
    />
  </section>
</template>
