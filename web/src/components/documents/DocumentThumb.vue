<script setup lang="ts">
/** The first page or the photo; a document without one shows its type's icon. Decorative: the title names it. */
import { FileImage, FileText } from "lucide-vue-next";
import { computed, ref } from "vue";
import { thumbnailUrl, type DocumentSummary } from "@/api/documents";

const props = defineProps<{
  spaceId: string;
  document: Pick<DocumentSummary, "id" | "processedAt" | "hasThumbnail" | "contentType">;
}>();
const broken = ref(false);
/** A landscape photo is shown whole; a page or a tall receipt fills the frame from the top. */
const wide = ref(false);
const icon = computed(() =>
  props.document.contentType.startsWith("image/") ? FileImage : FileText,
);
</script>

<template>
  <img
    v-if="document.hasThumbnail && !broken"
    :src="thumbnailUrl(spaceId, document)"
    alt=""
    loading="lazy"
    decoding="async"
    class="size-full object-top"
    :class="wide ? 'object-contain' : 'object-cover'"
    @load="
      wide =
        ($event.target as HTMLImageElement).naturalWidth >
        ($event.target as HTMLImageElement).naturalHeight
    "
    @error="broken = true"
  />
  <div v-else class="grid size-full place-items-center text-muted">
    <component :is="icon" class="size-8" :stroke-width="1.5" aria-hidden="true" />
  </div>
</template>
