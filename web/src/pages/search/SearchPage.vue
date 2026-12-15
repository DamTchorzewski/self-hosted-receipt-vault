<script setup lang="ts">
/**
 * Search over the space's documents: by the words on them (matched words marked in a line of text), or by what they
 * are about with the local model, where time words ("last spring", "zeszłej wiosny") narrow the dates.
 */
import { CalendarRange, Search, SearchX, Sparkles, TextSearch } from "lucide-vue-next";
import { useRoute, useRouter } from "vue-router";
import { computed, onMounted, ref } from "vue";
import { useMe } from "@/api/account";
import { problemMessage } from "@/api/client";
import { useDocuments } from "@/api/documents";
import { useSearchByMeaning } from "@/api/search";
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";
import DocumentRow from "@/components/documents/DocumentRow.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import { formatIsoDate } from "@/lib/extraction";
import { useCurrentSpace } from "@/lib/space";
import { useDocumentQuery } from "../documents/useDocumentQuery";

const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const { typed, filter } = useDocumentQuery();
const route = useRoute();
const router = useRouter();
const byMeaning = computed(() => route.query.by === "meaning");
function setMode(meaning: boolean): void {
  const query = { ...route.query };
  if (meaning) query.by = "meaning";
  else delete query.by;
  void router.replace({ query });
}
const query = computed(() => ({ q: filter.value.q }));
const searching = computed(() => Boolean(filter.value.q));
const results = useDocuments(
  computed(() => (searching.value && !byMeaning.value ? spaceId.value : undefined)),
  query,
);
const meaning = useSearchByMeaning(
  computed(() => (byMeaning.value ? spaceId.value : undefined)),
  computed(() => filter.value.q ?? ""),
);
const percent = (score: number) => `${Math.round(score * 100)}%`;
const items = computed(() => results.data.value?.pages.flatMap((page) => page.items) ?? []);
const total = computed(() => results.data.value?.pages[0]?.total ?? 0);
const field = ref<HTMLInputElement>();
onMounted(() => field.value?.focus());
</script>

<template>
  <PageHeader
    title="Search"
    lead="Find a document by any word on it, its title or its tags, or by what it is about."
  />

  <div
    class="mb-4 inline-flex rounded-control border border-border p-0.5"
    role="group"
    aria-label="Search by"
  >
    <button
      type="button"
      class="min-h-9 rounded-[calc(var(--radius-control)-2px)] px-3 text-sm font-semibold"
      :class="!byMeaning ? 'bg-primary-wash text-text' : 'text-muted hover:text-text'"
      :aria-pressed="!byMeaning"
      @click="setMode(false)"
    >
      Words
    </button>
    <button
      type="button"
      class="inline-flex min-h-9 items-center gap-1.5 rounded-[calc(var(--radius-control)-2px)] px-3 text-sm font-semibold"
      :class="byMeaning ? 'bg-primary-wash text-text' : 'text-muted hover:text-text'"
      :aria-pressed="byMeaning"
      @click="setMode(true)"
    >
      <Sparkles class="size-4" aria-hidden="true" /> Meaning
    </button>
  </div>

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
      :placeholder="
        byMeaning ? 'The drill I bought last spring…' : 'A shop, a product, a serial number…'
      "
      class="min-h-13 w-full rounded-panel border border-border-strong bg-surface pl-12 pr-4 text-base placeholder:text-muted focus-visible:border-primary"
    />
  </div>

  <EmptyState
    v-if="!searching && byMeaning"
    title="Describe what you are looking for"
    body="The local model finds documents by what they are about, in Polish or English: “wiertarka kupiona zeszłej wiosny” or “the fridge warranty”. Time words such as “last spring” or “w marcu 2025” keep only those dates."
    :icon="Sparkles"
  />
  <EmptyState
    v-else-if="!searching"
    title="Type what you remember"
    body="Words are found by their beginning and without Polish accents, so “pila lanc” finds “Piła łańcuchowa”. English words also match their other forms."
    :icon="TextSearch"
  />
  <template v-else-if="byMeaning">
    <FormError v-if="meaning.isError.value" :message="problemMessage(meaning.error.value)" />
    <template v-else-if="meaning.data.value && spaceId">
      <EmptyState
        v-if="!meaning.data.value.available"
        title="Search by meaning is off"
        body="It needs the local model: the administrator sets OLLAMA_URL and pulls an embedding model (docs/configuration.md). Search by words works as before."
        :icon="Sparkles"
      />
      <template v-else>
        <p
          class="mb-3 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted"
          aria-live="polite"
        >
          <span>
            {{ meaning.data.value.results.length }}
            {{ meaning.data.value.results.length === 1 ? "document" : "documents" }} about “{{
              filter.q
            }}”
          </span>
          <span
            v-if="meaning.data.value.when"
            class="inline-flex items-center gap-1 rounded-full border border-border px-2 py-0.5"
          >
            <CalendarRange class="size-3.5" aria-hidden="true" />
            {{ meaning.data.value.when.label }}
          </span>
          <span v-if="meaning.data.value.waiting > 0">
            {{ meaning.data.value.waiting }} still being prepared
          </span>
        </p>
        <EmptyState
          v-if="!meaning.data.value.results.length"
          title="Nothing about that"
          body="Try other words, or search by words instead."
          :icon="SearchX"
        />
        <ul
          v-else
          class="divide-y divide-border overflow-hidden rounded-panel border border-border bg-surface"
          aria-label="Results"
        >
          <li v-for="hit in meaning.data.value.results" :key="hit.id">
            <RouterLink
              :to="{ name: 'document', params: { id: hit.id } }"
              class="flex items-start justify-between gap-4 px-4 py-3 hover:bg-raised"
            >
              <span class="min-w-0">
                <span class="block font-semibold">{{ hit.title }}</span>
                <span v-if="hit.snippet" class="mt-0.5 line-clamp-2 block text-sm text-muted">{{
                  hit.snippet
                }}</span>
              </span>
              <span class="shrink-0 text-right text-sm text-muted">
                <span v-if="hit.datedOn" class="figures block">{{
                  formatIsoDate(hit.datedOn)
                }}</span>
                <span class="figures block" :aria-label="`${percent(hit.score)} match`">{{
                  percent(hit.score)
                }}</span>
              </span>
            </RouterLink>
          </li>
        </ul>
      </template>
    </template>
  </template>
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
