<script setup lang="ts">
/** Says a document is still being read, or could not be read; a ready document needs no badge. */
import { CircleAlert, LoaderCircle } from "lucide-vue-next";
import type { DocumentStatus } from "@/api/documents";

defineProps<{ status: DocumentStatus }>();
</script>

<template>
  <span
    v-if="status === 'PROCESSING'"
    class="inline-flex items-center gap-1.5 rounded-full border border-steel/50 bg-surface px-2 py-0.5 text-xs font-semibold text-steel"
  >
    <LoaderCircle class="size-3.5 motion-safe:animate-spin" aria-hidden="true" />
    Reading
  </span>
  <span
    v-else-if="status === 'FAILED'"
    class="inline-flex items-center gap-1.5 rounded-full border border-danger/60 bg-danger-wash px-2 py-0.5 text-xs font-semibold text-danger"
  >
    <CircleAlert class="size-3.5" aria-hidden="true" />
    Not read
  </span>
</template>
