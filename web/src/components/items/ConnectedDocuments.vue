<script setup lang="ts">
/** The documents of one item as chips (its receipt, expense documents, warranty papers), each opening the document. */
import { FileText, Receipt } from "lucide-vue-next";
import { computed } from "vue";
import { RouterLink } from "vue-router";
import type { ItemDetail } from "@/api/items";
import type { Coverage } from "@/api/warranties";
import { connectedDocuments } from "@/lib/connections";

const props = defineProps<{ item: ItemDetail; coverages: Coverage[] }>();
const documents = computed(() => connectedDocuments(props.item, props.coverages));
</script>

<template>
  <ul v-if="documents.length" class="flex flex-wrap gap-2" aria-label="Connected documents">
    <li v-for="document in documents" :key="document.id" class="min-w-0 max-w-full">
      <RouterLink
        :to="`/documents/${document.id}`"
        class="inline-flex min-h-9 max-w-full items-center gap-1.5 rounded-control border border-border bg-raised px-3 text-sm hover:border-border-strong"
      >
        <Receipt
          v-if="document.roles.includes('Receipt')"
          class="size-4 shrink-0 text-muted"
          aria-hidden="true"
        />
        <FileText v-else class="size-4 shrink-0 text-muted" aria-hidden="true" />
        <span class="shrink-0 text-muted">{{ document.roles.join(" · ") }}</span>
        <span class="truncate">{{ document.title }}</span>
      </RouterLink>
    </li>
  </ul>
  <p v-else class="text-sm text-muted">No documents yet.</p>
</template>
