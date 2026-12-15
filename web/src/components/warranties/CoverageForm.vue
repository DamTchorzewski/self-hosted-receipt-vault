<script setup lang="ts">
/**
 * Adding or changing a warranty or date. Each kind suggests how long it lasts (two years for a warranty and the
 * statutory warranty, a year for insurance, every year for inspections and service); the end follows the start until
 * it is changed by hand.
 */
import { computed, reactive, ref, watch } from "vue";
import { problemMessage } from "@/api/client";
import { useDocuments } from "@/api/documents";
import { useItems } from "@/api/items";
import {
  useSaveCoverage,
  type Coverage,
  type CoverageInput,
  type CoverageKind,
} from "@/api/warranties";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import SelectField from "@/components/ui/SelectField.vue";
import TextField from "@/components/ui/TextField.vue";
import { COVERAGE_DEFAULTS, COVERAGE_KIND_OPTIONS, plusMonths } from "@/lib/warranties";

const props = defineProps<{
  spaceId: string;
  coverage?: Coverage;
  itemId?: string;
  itemName?: string;
}>();
const emit = defineEmits<{ saved: [Coverage]; cancel: [] }>();

const spaceId = computed<string | undefined>(() => props.spaceId);
const save = useSaveCoverage(spaceId);
const items = useItems(spaceId, ref({}));
const documents = useDocuments(spaceId, ref({}), 50);
const today = new Date().toISOString().slice(0, 10);

interface Draft {
  kind: CoverageKind;
  title: string;
  itemId: string;
  documentId: string;
  startsOn: string;
  endsOn: string;
  repeatMonths: string;
  provider: string;
  notes: string;
}

const c = props.coverage;
const draft = reactive<Draft>({
  kind: c?.kind ?? "WARRANTY",
  title: c?.title ?? props.itemName ?? "",
  itemId: c?.item?.id ?? props.itemId ?? "",
  documentId: c?.document?.id ?? "",
  startsOn: c?.startsOn ?? today,
  endsOn: c?.endsOn ?? plusMonths(today, 24),
  repeatMonths: c?.repeatMonths ? String(c.repeatMonths) : "",
  provider: c?.provider ?? "",
  notes: c?.notes ?? "",
});
/** The end follows the kind and the start until someone types an end date. */
const endTouched = ref(c !== undefined);

function suggestEnd(): void {
  if (endTouched.value) return;
  const months = draft.repeatMonths
    ? Number(draft.repeatMonths)
    : COVERAGE_DEFAULTS[draft.kind].months;
  if (draft.startsOn) draft.endsOn = plusMonths(draft.startsOn, months);
}
watch(
  () => draft.kind,
  (kind) => {
    if (c) return;
    draft.repeatMonths = COVERAGE_DEFAULTS[kind].repeats
      ? String(COVERAGE_DEFAULTS[kind].months)
      : "";
    suggestEnd();
  },
);
watch(() => [draft.startsOn, draft.repeatMonths], suggestEnd);

const itemOptions = computed(() => [
  { value: "", label: "No item" },
  ...(items.data.value?.items ?? []).map((i) => ({ value: i.id, label: i.name })),
]);
const documentOptions = computed(() => [
  { value: "", label: "No document" },
  ...(documents.data.value?.pages[0]?.items ?? []).map((d) => ({ value: d.id, label: d.title })),
]);
const error = ref("");

async function submit(): Promise<void> {
  error.value = "";
  if (draft.endsOn < draft.startsOn) {
    error.value = "The end cannot come before the start.";
    return;
  }
  const body: CoverageInput = {
    kind: draft.kind,
    title: draft.title.trim(),
    itemId: draft.itemId || undefined,
    documentId: draft.documentId || undefined,
    startsOn: draft.startsOn,
    endsOn: draft.endsOn,
    repeatMonths: draft.repeatMonths ? Number(draft.repeatMonths) : undefined,
    provider: draft.provider.trim() || undefined,
    notes: draft.notes.trim() || undefined,
  };
  try {
    emit("saved", await save.mutateAsync({ id: c?.id, body }));
  } catch (e) {
    error.value = problemMessage(e);
  }
}
</script>

<template>
  <form
    class="grid gap-4 rounded-panel border border-border bg-surface p-5"
    :aria-label="c ? 'Change the date' : 'Add a warranty or date'"
    @submit.prevent="submit"
  >
    <FormError :message="error || null" />
    <div class="grid items-start gap-4 sm:grid-cols-2">
      <SelectField v-model="draft.kind" label="Kind" :options="COVERAGE_KIND_OPTIONS" />
      <TextField
        v-model="draft.title"
        label="Name"
        hint="What it covers, e.g. “Laptop warranty”."
      />
      <SelectField v-model="draft.itemId" label="Item" :options="itemOptions" />
      <SelectField v-model="draft.documentId" label="Document" :options="documentOptions" />
      <TextField v-model="draft.startsOn" type="date" label="From" />
      <div @input="endTouched = true">
        <TextField v-model="draft.endsOn" type="date" label="Until" />
      </div>
      <TextField
        v-model="draft.repeatMonths"
        type="number"
        label="Comes back every (months)"
        hint="Empty for a one-off; “Done” then moves it on."
        :required="false"
      />
      <TextField
        v-model="draft.provider"
        label="Who covers it"
        hint="The shop, maker or insurer."
        :required="false"
      />
    </div>
    <TextField v-model="draft.notes" label="Notes" :required="false" :maxlength="2000" />
    <div class="flex flex-wrap gap-3">
      <Button type="submit" :busy="save.isPending.value">{{
        c ? "Save changes" : "Add the date"
      }}</Button>
      <Button variant="secondary" @click="emit('cancel')">Cancel</Button>
    </div>
  </form>
</template>
