<script setup lang="ts">
/**
 * One document: its first page in the scan frame (steel while it is being read, closing in once when reading ends),
 * the details read from it to review (shop, date, total, lines), the title, kind and tags to edit, the text that was
 * read, and the file itself.
 */
import {
  ArrowLeft,
  Download,
  ExternalLink,
  FileQuestion,
  Package,
  RotateCw,
  Trash2,
} from "lucide-vue-next";
import { computed, ref, watch } from "vue";
import { RouterLink, useRoute, useRouter } from "vue-router";
import { useMe } from "@/api/account";
import { ApiProblem, problemMessage } from "@/api/client";
import {
  fileUrl,
  useChangeDocument,
  useDeleteDocument,
  useDocument,
  useDocumentTags,
  useReadAgain,
  type DocumentKind,
} from "@/api/documents";
import ConfirmDialog from "@/components/ConfirmDialog.vue";
import EmptyState from "@/components/EmptyState.vue";
import DocumentStatusBadge from "@/components/documents/DocumentStatusBadge.vue";
import ExtractionPanel from "@/components/extraction/ExtractionPanel.vue";
import { useItems } from "@/api/items";
import DocumentThumb from "@/components/documents/DocumentThumb.vue";
import ScanView from "@/components/documents/ScanView.vue";
import { useExtraction } from "@/api/extraction";
import type { ReadDetails } from "@/lib/scan";
import TagEditor from "@/components/documents/TagEditor.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import SelectField from "@/components/ui/SelectField.vue";
import TextField from "@/components/ui/TextField.vue";
import {
  KIND_LABELS,
  KIND_OPTIONS,
  TEXT_SOURCE_LABELS,
  formatBytes,
  formatDate,
} from "@/lib/documents";
import { useCurrentSpace } from "@/lib/space";

const route = useRoute();
const router = useRouter();
const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const canEdit = computed(() => space.value !== undefined && space.value.role !== "VIEWER");
const id = computed(() => String(route.params.id));

const document = useDocument(spaceId, id);
const tags = useDocumentTags(spaceId);
const change = useChangeDocument(spaceId, id);
const remove = useDeleteDocument(spaceId, id);
const readAgain = useReadAgain(spaceId, id);
/** The details read, shared with the panel's query, so the scan can mark the lines they came from. */
const extraction = useExtraction(spaceId, id, () => false);
const readDetails = computed<ReadDetails | null>(() => {
  const fields = extraction.data.value?.fields;
  if (!fields) return null;
  return {
    vendor: fields.vendor?.value,
    taxId: fields.taxId?.value,
    number: fields.number?.value,
    date: fields.date?.value,
    total: fields.total?.value,
    vat: fields.vat?.value,
    product: fields.product?.value,
    serialNumber: fields.serialNumber?.value,
    lines: fields.lines.items.map((line) => line.name),
  };
});
const linkedItems = useItems(
  spaceId,
  computed(() => ({ document: id.value })),
);

const title = ref("");
const kind = ref<DocumentKind>("OTHER");
const tagList = ref<string[]>([]);
const saved = ref(false);
const confirming = ref(false);
const justRead = ref(false);

watch(
  () => document.data.value,
  (value, previous) => {
    if (!value) return;
    if (!previous || previous.id !== value.id || !change.isPending.value) {
      title.value = value.title;
      kind.value = value.kind;
      tagList.value = [...value.tags];
    }
    // The frame closes in once when the reading this page waited for ends.
    if (previous?.status === "PROCESSING" && value.status !== "PROCESSING") justRead.value = true;
  },
  { immediate: true },
);

/** The details are read after the text, and the local AI can take minutes: a page opened soon after waits for them. */
const readLately = computed(() => {
  const at = document.data.value?.processedAt;
  return at !== undefined && Date.now() - Date.parse(at) < 10 * 60_000;
});

const dirty = computed(() => {
  const value = document.data.value;
  return (
    value !== undefined &&
    (title.value.trim() !== value.title ||
      kind.value !== value.kind ||
      tagList.value.join("\n") !== value.tags.join("\n"))
  );
});
const notFound = computed(
  () => document.error.value instanceof ApiProblem && document.error.value.status === 404,
);

async function save(): Promise<void> {
  saved.value = false;
  await change.mutateAsync({ title: title.value.trim(), kind: kind.value, tags: tagList.value });
  saved.value = true;
}

async function destroy(): Promise<void> {
  await remove.mutateAsync();
  await router.replace("/documents");
}
</script>

<template>
  <RouterLink
    to="/documents"
    class="mb-4 inline-flex items-center gap-1.5 text-sm font-semibold text-muted hover:text-text"
  >
    <ArrowLeft class="size-4" aria-hidden="true" />
    Documents
  </RouterLink>

  <template v-if="notFound">
    <h1 class="mb-6 text-[1.75rem] font-bold tracking-[-0.025em]">Document not found</h1>
    <EmptyState
      title="There is no such document here"
      body="It may have been deleted, or it belongs to another space. Switch the space, or go back to the documents."
      :icon="FileQuestion"
    />
  </template>

  <FormError v-else-if="document.isError.value" :message="problemMessage(document.error.value)" />

  <div
    v-else-if="document.data.value && spaceId"
    class="grid gap-8 lg:grid-cols-[minmax(0,22rem)_minmax(0,1fr)]"
  >
    <aside
      class="mx-auto w-full max-w-[17rem] sm:max-w-xs lg:sticky lg:top-24 lg:max-w-none lg:self-start"
    >
      <div
        class="scan-frame"
        :class="{
          'scan-frame-reading': document.data.value.status === 'PROCESSING',
          'scan-frame-lock': justRead,
        }"
      >
        <ScanView
          v-if="document.data.value.layout && document.data.value.hasThumbnail"
          :space-id="spaceId"
          :document="document.data.value"
          :details="readDetails"
          :href="fileUrl(spaceId, document.data.value.id)"
        />
        <a
          v-else
          :href="fileUrl(spaceId, document.data.value.id)"
          target="_blank"
          rel="noopener"
          class="block aspect-[4/5] overflow-hidden rounded-panel border border-border bg-raised"
        >
          <DocumentThumb :space-id="spaceId" :document="document.data.value" />
          <span class="sr-only">Open the original of {{ document.data.value.title }}</span>
        </a>
      </div>
      <div class="mt-4 flex flex-wrap gap-3">
        <a
          :href="fileUrl(spaceId, document.data.value.id)"
          target="_blank"
          rel="noopener"
          class="inline-flex min-h-10 items-center gap-2 rounded-control border border-border-strong bg-surface px-4 text-[0.9375rem] font-semibold hover:bg-raised"
        >
          <ExternalLink class="size-[1.125rem]" aria-hidden="true" />
          Open original
        </a>
        <a
          :href="fileUrl(spaceId, document.data.value.id, true)"
          class="inline-flex min-h-10 items-center gap-2 rounded-control border border-border-strong bg-surface px-4 text-[0.9375rem] font-semibold hover:bg-raised"
        >
          <Download class="size-[1.125rem]" aria-hidden="true" />
          Download
        </a>
      </div>
    </aside>

    <div class="min-w-0">
      <header class="mb-6">
        <p class="mb-2 flex items-center gap-3 text-sm text-muted">
          <span>{{ KIND_LABELS[document.data.value.kind] }}</span>
          <DocumentStatusBadge :status="document.data.value.status" />
        </p>
        <h1
          class="break-words text-[1.75rem] font-bold leading-tight tracking-[-0.025em] sm:text-[2rem]"
        >
          {{ document.data.value.title }}
        </h1>
      </header>

      <div
        v-if="document.data.value.status === 'FAILED'"
        class="mb-6 rounded-panel border border-danger/60 bg-danger-wash p-4"
        role="status"
      >
        <p class="font-semibold">This document could not be read.</p>
        <p class="mt-1 text-[0.9375rem] text-muted">
          {{ document.data.value.failure ?? "Reading failed." }} The file itself is kept.
        </p>
        <Button
          v-if="canEdit"
          variant="secondary"
          class="mt-3"
          :busy="readAgain.isPending.value"
          @click="readAgain.mutate()"
        >
          <RotateCw class="size-[1.125rem]" aria-hidden="true" />
          Read again
        </Button>
      </div>

      <ExtractionPanel
        v-if="document.data.value.status !== 'FAILED'"
        :space-id="spaceId"
        :document-id="id"
        :waiting="document.data.value.status === 'PROCESSING' || justRead || readLately"
        :can-edit="canEdit"
      />

      <section
        v-if="linkedItems.data.value?.items.length"
        class="mb-8"
        aria-labelledby="linked-items-title"
      >
        <h2 id="linked-items-title" class="mb-2 text-lg font-bold">Belongs to</h2>
        <ul class="flex flex-wrap gap-2">
          <li v-for="item in linkedItems.data.value.items" :key="item.id">
            <RouterLink
              :to="`/items/${item.id}`"
              class="inline-flex min-h-9 items-center gap-1.5 rounded-full border border-border bg-raised px-3 text-sm hover:border-border-strong"
            >
              <Package class="size-4 text-muted" aria-hidden="true" />
              {{ item.name }}
            </RouterLink>
          </li>
        </ul>
      </section>

      <h2 v-if="canEdit" id="filing-title" class="mb-3 text-lg font-bold">How it is filed</h2>
      <form
        v-if="canEdit"
        class="grid gap-5 rounded-panel border border-border bg-surface p-5"
        aria-labelledby="filing-title"
        @submit.prevent="save"
      >
        <TextField v-model="title" label="Title" :maxlength="200" />
        <SelectField v-model="kind" label="Kind" :options="KIND_OPTIONS" />
        <TagEditor
          v-model="tagList"
          :suggestions="(tags.data.value ?? []).map((tag) => tag.name)"
        />
        <FormError v-if="change.isError.value" :message="problemMessage(change.error.value)" />
        <div class="flex flex-wrap items-center gap-3">
          <Button type="submit" :busy="change.isPending.value" :disabled="!dirty || !title.trim()"
            >Save changes</Button
          >
          <p v-if="saved && !dirty" class="text-sm text-muted" role="status">Changes saved.</p>
        </div>
      </form>
      <ul
        v-else-if="document.data.value.tags.length"
        class="flex flex-wrap gap-1.5"
        aria-label="Tags"
      >
        <li
          v-for="tag in document.data.value.tags"
          :key="tag"
          class="rounded-full border border-border bg-raised px-2.5 py-0.5 text-sm"
        >
          {{ tag }}
        </li>
      </ul>

      <section class="mt-8" aria-labelledby="text-title">
        <div class="mb-2 flex flex-wrap items-baseline justify-between gap-2">
          <h2 id="text-title" class="text-lg font-bold">Text on the document</h2>
          <p v-if="document.data.value.textSource" class="text-sm text-muted">
            {{ TEXT_SOURCE_LABELS[document.data.value.textSource] }}
          </p>
        </div>
        <p
          v-if="document.data.value.status === 'PROCESSING'"
          class="rounded-panel border border-border bg-surface p-4 text-[0.9375rem] text-muted"
          role="status"
        >
          Reading the document. The text appears here in a moment.
        </p>
        <pre
          v-else-if="document.data.value.content"
          tabindex="0"
          aria-labelledby="text-title"
          class="max-h-[28rem] overflow-auto whitespace-pre-wrap break-words rounded-panel border border-border bg-surface p-4 font-mono text-sm leading-relaxed"
          >{{ document.data.value.content }}</pre>
        <p
          v-else
          class="rounded-panel border border-border bg-surface p-4 text-[0.9375rem] text-muted"
        >
          No text was found on this document. A photo or scan is read with OCR when the server has
          it installed; you can still find the document by its title and tags.
        </p>
      </section>

      <section class="mt-8" aria-labelledby="file-title">
        <h2 id="file-title" class="mb-2 text-lg font-bold">File</h2>
        <dl
          class="grid gap-x-6 gap-y-2 rounded-panel border border-border bg-surface p-4 text-[0.9375rem] sm:grid-cols-[max-content_1fr]"
        >
          <dt class="text-muted">Name</dt>
          <dd class="break-all">{{ document.data.value.originalName }}</dd>
          <dt class="text-muted">Size</dt>
          <dd class="figures font-mono">{{ formatBytes(document.data.value.sizeBytes) }}</dd>
          <template v-if="document.data.value.pageCount">
            <dt class="text-muted">Pages</dt>
            <dd class="figures font-mono">{{ document.data.value.pageCount }}</dd>
          </template>
          <dt class="text-muted">Added</dt>
          <dd>
            <time class="figures" :datetime="document.data.value.uploadedAt">{{
              formatDate(document.data.value.uploadedAt)
            }}</time>
          </dd>
          <dt class="text-muted">SHA-256</dt>
          <dd class="break-all font-mono text-sm">{{ document.data.value.sha256 }}</dd>
        </dl>
      </section>

      <div v-if="canEdit" class="mt-8 flex flex-wrap gap-3 border-t border-border pt-6">
        <Button
          v-if="document.data.value.status === 'READY'"
          variant="secondary"
          :busy="readAgain.isPending.value"
          @click="readAgain.mutate()"
        >
          <RotateCw class="size-[1.125rem]" aria-hidden="true" />
          Read again
        </Button>
        <Button variant="danger" @click="confirming = true">
          <Trash2 class="size-[1.125rem]" aria-hidden="true" />
          Delete document
        </Button>
        <FormError v-if="remove.isError.value" :message="problemMessage(remove.error.value)" />
      </div>
      <ConfirmDialog
        v-model:open="confirming"
        title="Delete this document?"
        :description="`“${document.data.value.title}” and its file are deleted for everyone in this space. This cannot be undone.`"
        action="Delete document"
        @confirm="destroy"
      />
    </div>
  </div>
</template>
