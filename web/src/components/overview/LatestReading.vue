<script setup lang="ts">
/**
 * The overview's "last receipt read" panel: the document's first page in a scan frame beside the details OwnLedger
 * read from it (shop, date, total, product, warranty) and how sure it is. A document not read yet says so.
 */
import { ScanLine } from "lucide-vue-next";
import { computed } from "vue";
import { RouterLink } from "vue-router";
import type { DocumentSummary } from "@/api/documents";
import { useExtraction, type Finding } from "@/api/extraction";
import DocumentThumb from "@/components/documents/DocumentThumb.vue";
import ConfidenceBadge from "@/components/extraction/ConfidenceBadge.vue";
import { formatIsoDate } from "@/lib/extraction";

const props = defineProps<{ spaceId: string; document: DocumentSummary }>();

const extraction = useExtraction(
  computed(() => props.spaceId),
  computed(() => props.document.id),
  () => false,
);
const fields = computed(() => extraction.data.value?.fields);

function text(finding: Finding | undefined): string {
  return finding?.value?.trim() ? finding.value : "–";
}
const total = computed(() => {
  const f = fields.value;
  if (!f?.total?.value) return "–";
  return f.currency?.value ? `${f.total.value} ${f.currency.value}` : f.total.value;
});
const warranty = computed(() => {
  const months = Number(fields.value?.warrantyMonths?.value);
  return Number.isFinite(months) && months > 0 ? `${months} months` : "–";
});
</script>

<template>
  <section
    class="flex flex-col rounded-panel border border-border bg-surface"
    aria-labelledby="reading-title"
  >
    <div class="flex items-center justify-between gap-3 border-b border-border px-5 py-4">
      <h2 id="reading-title" class="text-lg font-bold">Last receipt read</h2>
      <RouterLink
        :to="`/documents/${document.id}`"
        class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
        >Open the document</RouterLink
      >
    </div>
    <div class="grid flex-1 gap-5 p-5 sm:grid-cols-[minmax(0,12rem)_minmax(0,1fr)]">
      <div
        class="scan-frame relative aspect-[4/5] overflow-hidden rounded-control border border-border"
      >
        <DocumentThumb :space-id="spaceId" :document="document" />
        <span class="corner tl" aria-hidden="true"></span>
        <span class="corner tr" aria-hidden="true"></span>
        <span class="corner bl" aria-hidden="true"></span>
        <span class="corner br" aria-hidden="true"></span>
      </div>
      <div v-if="fields" class="grid content-start gap-3">
        <dl class="grid grid-cols-2 gap-3">
          <div class="field col-span-2">
            <dt>Shop</dt>
            <dd class="truncate">{{ text(fields.vendor) }}</dd>
          </div>
          <div class="field">
            <dt>Date</dt>
            <dd>{{ fields.date?.value ? formatIsoDate(fields.date.value) : "–" }}</dd>
          </div>
          <div class="field">
            <dt>Total</dt>
            <dd class="tabular-nums">{{ total }}</dd>
          </div>
        </dl>
        <dl class="grid gap-3">
          <div class="field">
            <dt>Product</dt>
            <dd class="truncate">{{ text(fields.product) }}</dd>
          </div>
          <div class="field">
            <dt>Warranty found</dt>
            <dd>{{ warranty }}</dd>
          </div>
          <div class="field">
            <dt>How sure</dt>
            <dd class="flex items-center justify-between gap-3">
              <span>{{
                extraction.data.value?.confirmedAt ? "Confirmed by you" : "Read, not confirmed yet"
              }}</span>
              <ConfidenceBadge
                v-if="extraction.data.value"
                :confidence="extraction.data.value.lowest"
                reason="The least sure of the fields read from this document."
              />
            </dd>
          </div>
        </dl>
      </div>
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
  padding: 0.625rem 0.875rem;
  min-width: 0;
}
.field dt {
  font-size: 0.8125rem;
  color: var(--color-muted);
}
.field dd {
  font-weight: 600;
}
.scan-frame {
  background:
    linear-gradient(var(--color-border) 1px, transparent 1px) 0 0 / 1.5rem 1.5rem,
    linear-gradient(90deg, var(--color-border) 1px, transparent 1px) 0 0 / 1.5rem 1.5rem,
    var(--color-bg);
}
.corner {
  position: absolute;
  width: 1.5rem;
  height: 1.5rem;
  border-color: var(--color-primary);
  border-style: solid;
  border-width: 0;
}
.tl {
  top: 0.5rem;
  left: 0.5rem;
  border-top-width: 3px;
  border-left-width: 3px;
}
.tr {
  top: 0.5rem;
  right: 0.5rem;
  border-top-width: 3px;
  border-right-width: 3px;
}
.bl {
  bottom: 0.5rem;
  left: 0.5rem;
  border-bottom-width: 3px;
  border-left-width: 3px;
}
.br {
  bottom: 0.5rem;
  right: 0.5rem;
  border-bottom-width: 3px;
  border-right-width: 3px;
}
</style>
