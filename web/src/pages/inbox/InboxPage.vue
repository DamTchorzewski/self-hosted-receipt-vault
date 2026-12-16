<script setup lang="ts">
/**
 * Where documents come in: the drop zone (and the phone camera), then the details waiting for review, what is still
 * being read or could not be read, then what came in last.
 */
import { Inbox } from "lucide-vue-next";
import { computed, ref } from "vue";
import { RouterLink } from "vue-router";
import { useMe } from "@/api/account";
import { useDocuments } from "@/api/documents";
import { useToReview } from "@/api/extraction";
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";
import DocumentRow from "@/components/documents/DocumentRow.vue";
import UploadZone from "@/components/documents/UploadZone.vue";
import ReviewRow from "@/components/extraction/ReviewRow.vue";
import { useCurrentSpace } from "@/lib/space";

const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const canEdit = computed(() => space.value !== undefined && space.value.role !== "VIEWER");

const recent = useDocuments(spaceId, ref({}), 12);
const items = computed(() => recent.data.value?.pages[0]?.items ?? []);
const attention = computed(() => items.value.filter((d) => d.status !== "READY"));
const review = useToReview(spaceId);
const toReview = computed(() => review.data.value?.items ?? []);
const done = computed(() => items.value.filter((d) => d.status === "READY").slice(0, 6));
</script>

<template>
  <PageHeader
    title="Inbox"
    :lead="
      space
        ? `New receipts and documents for “${space.name}”. Each is read as soon as it arrives.`
        : undefined
    "
  />

  <div v-if="spaceId" class="grid grid-cols-[minmax(0,1fr)] gap-10">
    <UploadZone v-if="canEdit" :space-id="spaceId" />
    <EmptyState
      v-else
      title="Viewers do not add documents"
      body="You can read everything in this space. Ask an owner to make you an editor to add receipts and documents."
      :icon="Inbox"
    />

    <section v-if="toReview.length" aria-labelledby="review-title">
      <div class="mb-3 flex items-baseline justify-between gap-3">
        <h2 id="review-title" class="text-lg font-bold">To review</h2>
        <p class="figures text-sm text-muted">
          {{ review.data.value?.total }}
          {{ review.data.value?.total === 1 ? "document" : "documents" }}
        </p>
      </div>
      <ul
        class="divide-y divide-border overflow-hidden rounded-panel border border-border bg-surface"
      >
        <ReviewRow v-for="item in toReview" :key="item.documentId" :item="item" />
      </ul>
    </section>

    <section v-if="attention.length" aria-labelledby="attention-title">
      <h2 id="attention-title" class="mb-3 text-lg font-bold">Being read or not read</h2>
      <ul
        class="divide-y divide-border overflow-hidden rounded-panel border border-border bg-surface"
      >
        <DocumentRow
          v-for="document in attention"
          :key="document.id"
          :space-id="spaceId"
          :document="document"
        />
      </ul>
    </section>

    <section v-if="done.length" aria-labelledby="recent-title">
      <div class="mb-3 flex items-baseline justify-between gap-3">
        <h2 id="recent-title" class="text-lg font-bold">Added lately</h2>
        <RouterLink
          to="/documents"
          class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
          >All documents</RouterLink
        >
      </div>
      <ul
        class="divide-y divide-border overflow-hidden rounded-panel border border-border bg-surface"
      >
        <DocumentRow
          v-for="document in done"
          :key="document.id"
          :space-id="spaceId"
          :document="document"
        />
      </ul>
    </section>
  </div>
</template>
