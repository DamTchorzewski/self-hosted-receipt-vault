<script setup lang="ts">
/** Every document of the space: search, filter by kind and tag, as a grid of first pages or as a list. */
import { FileText, LayoutGrid, List, Plus, Search, SearchX } from "lucide-vue-next";
import { computed, ref, watch } from "vue";
import { RouterLink } from "vue-router";
import { useMe } from "@/api/account";
import { useDocumentTags, useDocuments } from "@/api/documents";
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";
import DocumentCard from "@/components/documents/DocumentCard.vue";
import DocumentRow from "@/components/documents/DocumentRow.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import { problemMessage } from "@/api/client";
import { KIND_OPTIONS } from "@/lib/documents";
import { useCurrentSpace } from "@/lib/space";
import { useDocumentQuery } from "./useDocumentQuery";

const VIEW_KEY = "ownledger.documents.view";

const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const canEdit = computed(() => space.value !== undefined && space.value.role !== "VIEWER");
const { typed, filter, set } = useDocumentQuery();
const documents = useDocuments(spaceId, filter);
const tags = useDocumentTags(spaceId);
const view = ref<"grid" | "list">(localStorage.getItem(VIEW_KEY) === "list" ? "list" : "grid");
watch(view, (value) => localStorage.setItem(VIEW_KEY, value));

const items = computed(() => documents.data.value?.pages.flatMap((page) => page.items) ?? []);
const total = computed(() => documents.data.value?.pages[0]?.total ?? 0);
const filtering = computed(() => Boolean(filter.value.q || filter.value.tag || filter.value.kind));
const summary = computed(() => {
  const count = `${total.value} ${total.value === 1 ? "document" : "documents"}`;
  return filter.value.q ? `${count} match “${filter.value.q}”` : count;
});
const kind = computed({
  get: () => filter.value.kind ?? "",
  set: (value: string) => set({ kind: value || undefined }),
});
</script>

<template>
  <PageHeader
    title="Documents"
    lead="Every receipt, invoice, manual and warranty card you have filed."
  >
    <template #actions>
      <RouterLink
        v-if="canEdit"
        to="/inbox"
        class="inline-flex h-10 items-center gap-2 rounded-control bg-primary px-4 text-[0.9375rem] font-semibold text-on-primary hover:brightness-110"
      >
        <Plus class="size-[1.125rem]" aria-hidden="true" />
        Add documents
      </RouterLink>
    </template>
  </PageHeader>

  <div class="mb-4 flex flex-wrap items-end gap-3">
    <div class="relative min-w-56 flex-1">
      <label for="document-search" class="sr-only">Search documents</label>
      <Search
        class="pointer-events-none absolute left-3 top-1/2 size-[1.125rem] -translate-y-1/2 text-muted"
        aria-hidden="true"
      />
      <input
        id="document-search"
        v-model="typed"
        type="search"
        placeholder="Search the text, titles and tags"
        maxlength="200"
        class="min-h-11 w-full rounded-control border border-border-strong bg-surface pl-10 pr-3 text-[0.9375rem] placeholder:text-muted focus-visible:border-primary"
      />
    </div>
    <div>
      <label for="document-kind" class="sr-only">Kind of document</label>
      <select
        id="document-kind"
        v-model="kind"
        class="min-h-11 rounded-control border border-border-strong bg-surface px-2.5 text-[0.9375rem] focus-visible:border-primary"
      >
        <option value="">All kinds</option>
        <option v-for="option in KIND_OPTIONS" :key="option.value" :value="option.value">
          {{ option.label }}
        </option>
      </select>
    </div>
    <div class="flex rounded-control border border-border-strong" role="group" aria-label="View">
      <button
        type="button"
        class="grid size-11 place-items-center rounded-l-control"
        :class="view === 'grid' ? 'bg-raised text-text' : 'text-muted hover:text-text'"
        :aria-pressed="view === 'grid'"
        @click="view = 'grid'"
      >
        <LayoutGrid class="size-[1.125rem]" aria-hidden="true" />
        <span class="sr-only">Grid</span>
      </button>
      <button
        type="button"
        class="grid size-11 place-items-center rounded-r-control border-l border-border-strong"
        :class="view === 'list' ? 'bg-raised text-text' : 'text-muted hover:text-text'"
        :aria-pressed="view === 'list'"
        @click="view = 'list'"
      >
        <List class="size-[1.125rem]" aria-hidden="true" />
        <span class="sr-only">List</span>
      </button>
    </div>
  </div>

  <ul v-if="tags.data.value?.length" class="mb-5 flex flex-wrap gap-2" aria-label="Filter by tag">
    <li v-for="tag in tags.data.value" :key="tag.name">
      <button
        type="button"
        class="inline-flex min-h-8 items-center gap-1.5 rounded-full border px-3 text-sm transition-colors duration-150"
        :class="
          filter.tag === tag.name
            ? 'border-primary bg-primary-wash font-semibold text-text'
            : 'border-border bg-surface text-muted hover:border-border-strong hover:text-text'
        "
        :aria-pressed="filter.tag === tag.name"
        @click="set({ tag: filter.tag === tag.name ? undefined : tag.name })"
      >
        {{ tag.name }}
        <span class="figures font-mono text-xs">{{ tag.count }}</span>
      </button>
    </li>
  </ul>

  <FormError v-if="documents.isError.value" :message="problemMessage(documents.error.value)" />

  <template v-else-if="documents.data.value">
    <p class="mb-3 text-sm text-muted" aria-live="polite">{{ summary }}</p>

    <div v-if="!items.length && filtering" class="max-w-2xl">
      <EmptyState
        title="Nothing matches"
        body="Try fewer or shorter words: a search finds words by their beginning and ignores Polish accents. Or clear the filters."
        :icon="SearchX"
      >
        <Button variant="secondary" @click="set({ q: undefined, tag: undefined, kind: undefined })"
          >Clear the search and filters</Button
        >
      </EmptyState>
    </div>
    <EmptyState
      v-else-if="!items.length"
      title="No documents yet"
      body="Receipts, invoices, manuals and warranty cards you add are filed here, searchable by the text on them and by tag."
      :icon="FileText"
    >
      <RouterLink
        v-if="canEdit"
        to="/inbox"
        class="inline-flex h-10 items-center gap-2 rounded-control bg-primary px-4 text-[0.9375rem] font-semibold text-on-primary hover:brightness-110"
        >Add your first document</RouterLink
      >
    </EmptyState>

    <ul
      v-else-if="view === 'grid' && spaceId"
      class="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4 2xl:grid-cols-5"
      aria-label="Documents"
    >
      <li v-for="document in items" :key="document.id" class="flex">
        <DocumentCard class="w-full" :space-id="spaceId" :document="document" />
      </li>
    </ul>
    <ul
      v-else-if="spaceId"
      class="divide-y divide-border overflow-hidden rounded-panel border border-border bg-surface"
      aria-label="Documents"
    >
      <DocumentRow
        v-for="document in items"
        :key="document.id"
        :space-id="spaceId"
        :document="document"
      />
    </ul>

    <div v-if="documents.hasNextPage.value" class="mt-6 flex justify-center">
      <Button
        variant="secondary"
        :busy="documents.isFetchingNextPage.value"
        @click="documents.fetchNextPage()"
        >Show more</Button
      >
    </div>
  </template>
</template>
