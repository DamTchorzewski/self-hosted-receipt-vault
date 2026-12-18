<script setup lang="ts">
/**
 * The overview's receipt analysis panel: the last document's scan with the lines the details came from marked, beside
 * what OwnLedger read from it (shop, date, total, product, warranty), how far that warranty has run and how sure the
 * reading is. The title names what read it: the rules alone, or the rules with the local AI model. A document not
 * read yet says so.
 */
import { ScanLine } from "lucide-vue-next";
import { computed } from "vue";
import { RouterLink } from "vue-router";
import { fileUrl, useDocument, type DocumentSummary } from "@/api/documents";
import { useExtraction, type Finding } from "@/api/extraction";
import DocumentThumb from "@/components/documents/DocumentThumb.vue";
import ScanView from "@/components/documents/ScanView.vue";
import ConfidenceBadge from "@/components/extraction/ConfidenceBadge.vue";
import { formatIsoDate } from "@/lib/extraction";
import { money } from "@/lib/items";
import type { ReadDetails } from "@/lib/scan";
import { isoDay, warrantyProgress } from "@/lib/warranties";

const props = defineProps<{ spaceId: string; document: DocumentSummary }>();

const spaceId = computed(() => props.spaceId);
const id = computed(() => props.document.id);
const detail = useDocument(spaceId, id);
const extraction = useExtraction(spaceId, id, () => false);
const view = computed(() => extraction.data.value);
const fields = computed(() => view.value?.fields);

const engine = computed(() => {
  if (!view.value) return "";
  return view.value.method === "RULES_AND_AI" ? (view.value.model ?? "local AI") : "rules";
});
const details = computed<ReadDetails | null>(() => {
  const f = fields.value;
  if (!f) return null;
  return {
    vendor: f.vendor?.value,
    taxId: f.taxId?.value,
    number: f.number?.value,
    date: f.date?.value,
    total: f.total?.value,
    vat: f.vat?.value,
    product: f.product?.value,
    serialNumber: f.serialNumber?.value,
    lines: f.lines.items.map((line) => line.name),
  };
});

function text(finding: Finding | undefined): string {
  return finding?.value?.trim() ? finding.value : "–";
}
const total = computed(() => {
  const f = fields.value;
  if (!f?.total?.value) return "–";
  const amount = Number(f.total.value);
  if (f.currency?.value && Number.isFinite(amount)) return money(amount, f.currency.value);
  return f.currency?.value ? `${f.total.value} ${f.currency.value}` : f.total.value;
});
const months = computed(() => {
  const value = Number(fields.value?.warrantyMonths?.value);
  return Number.isFinite(value) && value > 0 ? value : null;
});
const progress = computed(() => {
  const bought = fields.value?.date?.value;
  return months.value && bought ? warrantyProgress(bought, months.value, isoDay(new Date())) : null;
});
const warranty = computed(() => {
  if (!months.value) return "–";
  return progress.value
    ? `${months.value} months (ends ${formatIsoDate(progress.value.ends)})`
    : `${months.value} months`;
});
const daysLeft = computed(() => {
  const left = progress.value?.daysLeft;
  if (left === undefined) return "";
  if (left < 0) return "Ended";
  return left === 1 ? "1 day left" : `${left} days left`;
});
</script>

<template>
  <section
    class="flex flex-col rounded-panel border border-border bg-surface"
    aria-labelledby="reading-title"
  >
    <div class="flex items-center justify-between gap-3 border-b border-border px-5 py-4">
      <h2 id="reading-title" class="text-lg font-bold">
        AI receipt analysis &amp; OCR<span v-if="engine" class="font-normal text-muted">
          – {{ engine }}</span
        >
      </h2>
      <RouterLink
        :to="`/documents/${document.id}`"
        class="shrink-0 text-sm font-semibold text-primary underline-offset-4 hover:underline"
        >Open the document</RouterLink
      >
    </div>
    <div class="grid flex-1 gap-4 p-5 sm:grid-cols-[minmax(0,11rem)_minmax(0,1fr)]">
      <div
        class="preview relative grid place-items-center self-start overflow-hidden rounded-control border border-border p-4"
      >
        <span class="corner tl" aria-hidden="true"></span>
        <span class="corner tr" aria-hidden="true"></span>
        <span class="corner bl" aria-hidden="true"></span>
        <span class="corner br" aria-hidden="true"></span>
        <ScanView
          v-if="detail.data.value?.layout && detail.data.value.hasThumbnail"
          class="relative w-full"
          :space-id="spaceId"
          :document="detail.data.value"
          :details="details"
          :href="fileUrl(spaceId, document.id)"
          bare
        />
        <div v-else class="relative aspect-[4/5] w-full">
          <DocumentThumb :space-id="spaceId" :document="document" />
        </div>
      </div>
      <dl v-if="fields" class="grid content-start gap-2 sm:grid-cols-[minmax(0,1fr)_auto_auto]">
        <div class="field">
          <dt>Shop</dt>
          <dd class="compact line-clamp-3 leading-snug break-words" :title="text(fields.vendor)">
            {{ text(fields.vendor) }}
          </dd>
        </div>
        <div class="field">
          <dt>Date</dt>
          <dd class="compact whitespace-nowrap">
            {{ fields.date?.value ? formatIsoDate(fields.date.value) : "–" }}
          </dd>
        </div>
        <div class="field">
          <dt>Total</dt>
          <dd class="compact whitespace-nowrap tabular-nums">{{ total }}</dd>
        </div>
        <div class="field sm:col-span-3">
          <dt>Product</dt>
          <dd class="truncate">{{ text(fields.product) }}</dd>
        </div>
        <div class="field sm:col-span-3">
          <dt>Warranty found</dt>
          <dd>{{ warranty }}</dd>
        </div>
        <div v-if="progress" class="field sm:col-span-3">
          <dt class="flex items-baseline justify-between gap-3">
            Warranty progress
            <span class="text-sm font-semibold text-primary tabular-nums">{{ daysLeft }}</span>
          </dt>
          <dd class="pt-2 pb-1">
            <span
              class="block h-1.5 overflow-hidden rounded-full bg-border"
              role="progressbar"
              aria-label="Share of the warranty used"
              :aria-valuenow="Math.round(progress.used * 100)"
              aria-valuemin="0"
              aria-valuemax="100"
            >
              <span
                class="block h-full rounded-full"
                :class="progress.daysLeft < 0 ? 'bg-muted' : 'bg-primary'"
                :style="{ width: `${Math.round(progress.used * 100)}%` }"
              ></span>
            </span>
          </dd>
        </div>
        <div class="field sm:col-span-3">
          <dt>Confidence</dt>
          <dd class="flex items-center justify-between gap-3">
            <span>{{ view?.confirmedAt ? "Confirmed by you" : "Not confirmed yet" }}</span>
            <ConfidenceBadge
              v-if="view"
              :confidence="view.lowest"
              reason="The least sure of the fields read from this document."
            />
          </dd>
        </div>
      </dl>
      <div v-else class="grid content-center justify-items-start gap-2 text-muted">
        <ScanLine class="size-6" :stroke-width="1.5" aria-hidden="true" />
        <p>
          {{
            extraction.isPending.value
              ? "Loading what was read…"
              : "The details of this document are not read yet."
          }}
        </p>
      </div>
    </div>
  </section>
</template>

<style scoped>
.field {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  padding: 0.5rem 0.75rem;
  min-width: 0;
}
.field dt {
  font-size: 0.75rem;
  color: var(--color-muted);
}
.field dd {
  font-size: 0.9375rem;
  font-weight: 600;
}
.field dd.compact {
  font-size: 0.875rem;
}
/* The scanner's view: a fine grid with a crosshair through the middle, lime brackets in the corners. */
.preview {
  --mark: var(--color-scan-mark);
  background:
    linear-gradient(
        color-mix(in oklch, var(--mark) 45%, transparent),
        color-mix(in oklch, var(--mark) 45%, transparent)
      )
      50% 0 / 1px 100% no-repeat,
    linear-gradient(
        color-mix(in oklch, var(--mark) 45%, transparent),
        color-mix(in oklch, var(--mark) 45%, transparent)
      )
      0 50% / 100% 1px no-repeat,
    linear-gradient(var(--color-border) 1px, transparent 1px) 0 0 / 1.25rem 1.25rem,
    linear-gradient(90deg, var(--color-border) 1px, transparent 1px) 0 0 / 1.25rem 1.25rem,
    var(--color-bg);
}
.corner {
  position: absolute;
  width: 1.5rem;
  height: 1.5rem;
  border-color: var(--mark);
  border-style: solid;
  border-width: 0;
}
.tl {
  top: 0.75rem;
  left: 0.75rem;
  border-top-width: 3px;
  border-left-width: 3px;
}
.tr {
  top: 0.75rem;
  right: 0.75rem;
  border-top-width: 3px;
  border-right-width: 3px;
}
.bl {
  bottom: 0.75rem;
  left: 0.75rem;
  border-bottom-width: 3px;
  border-left-width: 3px;
}
.br {
  bottom: 0.75rem;
  right: 0.75rem;
  border-bottom-width: 3px;
  border-right-width: 3px;
}
</style>
