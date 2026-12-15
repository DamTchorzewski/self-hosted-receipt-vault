<script setup lang="ts">
/** A document in the grid: its first page, title, kind, date and tags. The whole card opens it. */
import { RouterLink } from "vue-router";
import type { DocumentSummary } from "@/api/documents";
import { KIND_LABELS, formatDate } from "@/lib/documents";
import DocumentStatusBadge from "./DocumentStatusBadge.vue";
import DocumentThumb from "./DocumentThumb.vue";
import SnippetText from "./SnippetText.vue";

defineProps<{ spaceId: string; document: DocumentSummary }>();
</script>

<template>
  <article
    class="group relative flex flex-col overflow-hidden rounded-panel border border-border bg-surface transition-colors duration-150 hover:border-border-strong has-[a:focus-visible]:outline-2 has-[a:focus-visible]:outline-offset-2 has-[a:focus-visible]:outline-primary"
  >
    <div class="relative aspect-[4/5] overflow-hidden border-b border-border bg-raised">
      <DocumentThumb :space-id="spaceId" :document="document" />
      <div class="absolute left-2 top-2">
        <DocumentStatusBadge :status="document.status" />
      </div>
    </div>
    <div class="flex flex-1 flex-col gap-1.5 p-3.5">
      <h3 class="line-clamp-2 text-[0.9375rem] font-semibold leading-snug">
        <RouterLink
          :to="`/documents/${document.id}`"
          class="after:absolute after:inset-0 after:content-[''] focus-visible:outline-none"
          >{{ document.title }}</RouterLink
        >
      </h3>
      <p class="flex flex-wrap gap-x-3 text-sm text-muted">
        <span>{{ KIND_LABELS[document.kind] }}</span>
        <time class="figures" :datetime="document.uploadedAt">{{
          formatDate(document.uploadedAt)
        }}</time>
      </p>
      <SnippetText class="line-clamp-3" :snippet="document.snippet" />
      <ul v-if="document.tags.length" class="mt-auto flex flex-wrap gap-1 pt-1" aria-label="Tags">
        <li
          v-for="tag in document.tags"
          :key="tag"
          class="rounded-full border border-border bg-raised px-2 py-0.5 text-xs text-muted"
        >
          {{ tag }}
        </li>
      </ul>
    </div>
  </article>
</template>
