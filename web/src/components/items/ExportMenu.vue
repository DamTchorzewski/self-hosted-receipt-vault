<script setup lang="ts">
/**
 * The claim and sale exports of one or more items: a ZIP with the summary PDF and every receipt, or the summary alone.
 * Plain links, so the browser downloads the file with the session cookie.
 */
import { ChevronDown, FileDown } from "lucide-vue-next";
import { computed } from "vue";
import { exportUrl } from "@/api/exports";

const props = defineProps<{ spaceId: string; itemIds: string[]; label?: string }>();
const links = computed(() => [
  {
    href: exportUrl(props.spaceId, props.itemIds, "CLAIM"),
    title: "For a warranty claim",
    note: "ZIP: summary, receipts, warranty terms",
  },
  {
    href: exportUrl(props.spaceId, props.itemIds, "SALE"),
    title: "For a sale",
    note: "ZIP: summary with care and value, receipts",
  },
  {
    href: exportUrl(props.spaceId, props.itemIds, "CLAIM", "pdf"),
    title: "Claim summary only",
    note: "PDF",
  },
  {
    href: exportUrl(props.spaceId, props.itemIds, "SALE", "pdf"),
    title: "Sale summary only",
    note: "PDF",
  },
]);
</script>

<template>
  <details class="group relative">
    <summary
      class="inline-flex h-11 cursor-pointer list-none items-center gap-2 rounded-control border border-border-strong px-4 text-[0.9375rem] font-semibold hover:bg-raised [&::-webkit-details-marker]:hidden"
    >
      <FileDown class="size-[1.125rem]" aria-hidden="true" />
      {{ props.label ?? "Export" }}
      <ChevronDown class="size-4 transition-transform group-open:rotate-180" aria-hidden="true" />
    </summary>
    <ul
      class="absolute right-0 z-20 mt-2 w-72 overflow-hidden rounded-panel border border-border bg-surface shadow-lg"
      :aria-label="props.label ?? 'Export'"
    >
      <li v-for="link in links" :key="link.href" class="border-b border-border last:border-b-0">
        <a :href="link.href" download class="block px-4 py-2.5 hover:bg-raised">
          <span class="block text-[0.9375rem] font-semibold">{{ link.title }}</span>
          <span class="block text-sm text-muted">{{ link.note }}</span>
        </a>
      </li>
    </ul>
  </details>
</template>
