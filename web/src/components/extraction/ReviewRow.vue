<script setup lang="ts">
/** A document whose details wait for a member: shop, date and total as read, and the lowest confidence among them. */
import { RouterLink } from "vue-router";
import type { ReviewItem } from "@/api/extraction";
import { formatIsoDate, formatMoney } from "@/lib/extraction";
import ConfidenceBadge from "./ConfidenceBadge.vue";

defineProps<{ item: ReviewItem }>();

const REASON = {
  HIGH: "Every detail was read with high confidence.",
  CHECK: "Some details need a look before you confirm them.",
  LOW: "Some details were not found or look wrong.",
} as const;
</script>

<template>
  <li
    class="group relative flex items-center gap-3 px-4 py-3 sm:gap-4 transition-colors duration-150 hover:bg-raised has-[a:focus-visible]:outline-2 has-[a:focus-visible]:-outline-offset-2 has-[a:focus-visible]:outline-primary"
  >
    <div class="min-w-0 flex-1">
      <RouterLink
        :to="`/documents/${item.documentId}`"
        class="block truncate font-semibold after:absolute after:inset-0 after:content-[''] focus-visible:outline-none"
        >{{ item.vendor ?? item.title }}</RouterLink
      >
      <p class="truncate text-sm text-muted">
        <span v-if="item.vendor">{{ item.title }}</span>
        <span v-else>Shop not found</span>
      </p>
    </div>
    <time
      v-if="item.date"
      class="figures hidden w-28 text-sm text-muted sm:block"
      :datetime="item.date"
      >{{ formatIsoDate(item.date) }}</time
    >
    <span class="figures shrink-0 text-right font-mono tabular-nums sm:w-28">{{
      item.total === undefined ? "—" : formatMoney(item.total, item.currency)
    }}</span>
    <!-- Above the row link, so the reason can be read on hover and focus. -->
    <span class="relative z-10">
      <ConfidenceBadge :confidence="item.lowest" :reason="REASON[item.lowest]" />
    </span>
  </li>
</template>
