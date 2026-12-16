<script setup lang="ts">
/** A document in the list view: a small preview, title, kind, date and size in one row. */
import { RouterLink } from "vue-router";
import type { DocumentSummary } from "@/api/documents";
import { KIND_LABELS, formatBytes, formatDate } from "@/lib/documents";
import DocumentStatusBadge from "./DocumentStatusBadge.vue";
import DocumentThumb from "./DocumentThumb.vue";
import SnippetText from "./SnippetText.vue";

defineProps<{ spaceId: string; document: DocumentSummary }>();
</script>

<template>
  <li
    class="group relative flex items-center gap-4 px-4 py-3 transition-colors duration-150 hover:bg-raised has-[a:focus-visible]:outline-2 has-[a:focus-visible]:-outline-offset-2 has-[a:focus-visible]:outline-primary"
  >
    <div class="h-14 w-11 shrink-0 overflow-hidden rounded-md border border-border bg-raised">
      <DocumentThumb :space-id="spaceId" :document="document" />
    </div>
    <div class="min-w-0 flex-1">
      <p class="flex items-center gap-2">
        <RouterLink
          :to="`/documents/${document.id}`"
          class="truncate font-semibold after:absolute after:inset-0 after:content-[''] focus-visible:outline-none"
          >{{ document.title }}</RouterLink
        >
        <DocumentStatusBadge :status="document.status" />
      </p>
      <SnippetText :snippet="document.snippet" />
      <p v-if="!document.snippet && document.tags.length" class="truncate text-sm text-muted">
        {{ document.tags.join(", ") }}
      </p>
    </div>
    <span class="hidden w-28 text-sm text-muted md:block">{{ KIND_LABELS[document.kind] }}</span>
    <time class="figures hidden w-28 text-sm text-muted sm:block" :datetime="document.uploadedAt">{{
      formatDate(document.uploadedAt)
    }}</time>
    <span class="figures hidden w-20 text-right font-mono text-sm text-muted lg:block">{{
      formatBytes(document.sizeBytes)
    }}</span>
  </li>
</template>
