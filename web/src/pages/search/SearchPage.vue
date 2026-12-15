<script setup lang="ts">
/** Full-text search over the space's documents; matched words are marked in a line of each document's text. */
import { Search, SearchX, TextSearch } from "lucide-vue-next";
import { computed, onMounted, ref } from "vue";
import { useMe } from "@/api/account";
import { problemMessage } from "@/api/client";
import { useDocuments } from "@/api/documents";
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";
import DocumentRow from "@/components/documents/DocumentRow.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import { useCurrentSpace } from "@/lib/space";
import { useDocumentQuery } from "../documents/useDocumentQuery";

const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const { typed, filter } = useDocumentQuery();
const query = computed(() => ({ q: filter.value.q }));
const searching = computed(() => Boolean(filter.value.q));
const results = useDocuments(
  computed(() => (searching.value ? spaceId.value : undefined)),
  query,
);
const items = computed(() => results.data.value?.pages.flatMap((page) => page.items) ?? []);
const total = computed(() => results.data.value?.pages[0]?.total ?? 0);
const field = ref<HTMLInputElement>();
onMounted(() => field.value?.focus());
</script>

<template>
  <PageHeader title="Search" lead="Find a document by any word on it, its title or its tags." />

  <div class="relative mb-6 max-w-2xl">
    <label for="search-field" class="sr-only">Search documents</label>
    <Search
      class="pointer-events-none absolute left-4 top-1/2 size-5 -translate-y-1/2 text-muted"
      aria-hidden="true"
    />
    <input
      id="search-field"
      ref="field"
      v-model="typed"
      type="search"
      maxlength="200"
      placeholder="A shop, a product, a serial number…"
      class="min-h-13 w-full rounded-panel border border-border-strong bg-surface pl-12 pr-4 text-base placeholder:text-muted focus-visible:border-primary"
    />
  </div>

  <EmptyState
    v-if="!searching"
    title="Type what you remember"
    body="Words are found by their beginning and without Polish accents, so “pila lanc” finds “Piła łańcuchowa”. English words also match their other forms."
    :icon="TextSearch"
  />
  <FormError v-else-if="results.isError.value" :message="problemMessage(results.error.value)" />
  <template v-else-if="results.data.value && spaceId">
    <p class="mb-3 text-sm text-muted" aria-live="polite">
      {{ total }} {{ total === 1 ? "document matches" : "documents match" }} “{{ filter.q }}”
    </p>
    <EmptyState
      v-if="!items.length"
      title="Nothing matches"
      body="Try fewer or shorter words. A photo or scan is searchable once its text has been read."
      :icon="SearchX"
    />
    <ul
      v-else
      class="divide-y divide-border overflow-hidden rounded-panel border border-border bg-surface"
      aria-label="Results"
    >
      <DocumentRow
        v-for="document in items"
        :key="document.id"
        :space-id="spaceId"
        :document="document"
      />
    </ul>
    <div v-if="results.hasNextPage.value" class="mt-6 flex justify-center">
      <Button
        variant="secondary"
        :busy="results.isFetchingNextPage.value"
        @click="results.fetchNextPage()"
        >Show more</Button
      >
    </div>
  </template>
</template>
