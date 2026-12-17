<script setup lang="ts">
/**
 * The viewfinder: drop files on it, choose them, or (on a phone) take a photo. Each file shows how its upload went;
 * a file already in the space links to the document that has it. A camera photo is straightened first.
 */
import { Camera, CircleAlert, CircleCheck, Copy, LoaderCircle, ScanLine } from "lucide-vue-next";
import { computed, ref, toRef, watch } from "vue";
import { RouterLink } from "vue-router";
import { useUploads, type UploadState } from "@/api/documents";
import PhotoReview from "@/components/documents/PhotoReview.vue";
import Button from "@/components/ui/Button.vue";
import { pendingPhotos, takePendingPhotos } from "@/lib/capture";
import { ACCEPTED_FILES, formatBytes } from "@/lib/documents";

const props = defineProps<{ spaceId: string }>();
const { uploads, add, clearFinished } = useUploads(toRef(props, "spaceId"));
const picker = ref<HTMLInputElement>();
const camera = ref<HTMLInputElement>();
const over = ref(false);
/** Camera photos waiting for their review, one at a time. */
const photos = ref<File[]>([]);
const reviewing = computed(() => photos.value[0] ?? null);
let depth = 0;

// Photos taken with the phone's "Scan a receipt" button come here to be straightened and read.
watch(
  () => pendingPhotos.value.length,
  (waiting) => {
    if (waiting) photos.value = [...photos.value, ...takePendingPhotos()];
  },
  { immediate: true },
);

const finished = computed(() =>
  uploads.some((u) => u.state !== "waiting" && u.state !== "sending"),
);

function picked(event: Event): void {
  const input = event.target as HTMLInputElement;
  if (input.files?.length) add(Array.from(input.files));
  input.value = "";
}

function photographed(event: Event): void {
  const input = event.target as HTMLInputElement;
  if (input.files?.length) photos.value = [...photos.value, ...Array.from(input.files)];
  input.value = "";
}

function reviewed(file: File | null): void {
  if (file) add([file]);
  photos.value = photos.value.slice(1);
}

function enter(event: DragEvent): void {
  if (!event.dataTransfer?.types.includes("Files")) return;
  depth++;
  over.value = true;
}

function leave(): void {
  depth = Math.max(0, depth - 1);
  if (depth === 0) over.value = false;
}

function drop(event: DragEvent): void {
  depth = 0;
  over.value = false;
  if (event.dataTransfer?.files.length) add(Array.from(event.dataTransfer.files));
}

const STATE_TEXT: Record<UploadState, string> = {
  waiting: "Waiting",
  sending: "Sending",
  added: "Added, being read",
  duplicate: "Already in this space",
  failed: "Not added",
};
</script>

<template>
  <section aria-labelledby="upload-title">
    <div
      class="scan-frame transition-colors duration-150"
      :class="{ 'scan-frame-lock': over }"
      @dragenter.prevent="enter"
      @dragover.prevent
      @dragleave="leave"
      @drop.prevent="drop"
    >
      <div
        class="grid-texture flex flex-col items-center rounded-panel border px-6 py-10 text-center transition-colors duration-150 sm:py-12"
        :class="over ? 'border-primary bg-primary-wash' : 'border-border bg-surface'"
      >
        <ScanLine class="size-8 text-primary" :stroke-width="1.75" aria-hidden="true" />
        <h2 id="upload-title" class="mt-4 text-xl font-bold tracking-[-0.01em]">
          {{ over ? "Let go to add them" : "Drop receipts and documents here" }}
        </h2>
        <p class="mt-1.5 max-w-md text-[0.9375rem] text-muted">
          PDF, JPEG, PNG, TIFF or WebP. Each file is read in the background, and its text becomes
          searchable.
        </p>
        <div class="mt-6 flex flex-wrap justify-center gap-3">
          <Button @click="picker?.click()">Choose files</Button>
          <Button
            variant="secondary"
            class="[@media(pointer:fine)]:hidden"
            @click="camera?.click()"
          >
            <Camera class="size-[1.125rem]" aria-hidden="true" />
            Take a photo
          </Button>
        </div>
        <input
          ref="picker"
          type="file"
          multiple
          :accept="ACCEPTED_FILES"
          class="sr-only"
          tabindex="-1"
          aria-hidden="true"
          data-testid="upload-input"
          @change="picked"
        />
        <input
          ref="camera"
          type="file"
          accept="image/*"
          capture="environment"
          class="sr-only"
          tabindex="-1"
          aria-hidden="true"
          data-testid="camera-input"
          @change="photographed"
        />
      </div>
    </div>

    <div v-if="uploads.length" class="mt-6">
      <div class="mb-2 flex items-center justify-between gap-3">
        <h3 class="text-[0.9375rem] font-semibold">Uploads</h3>
        <Button v-if="finished" variant="quiet" @click="clearFinished">Clear finished</Button>
      </div>
      <ul
        class="divide-y divide-border overflow-hidden rounded-panel border border-border bg-surface"
        aria-live="polite"
      >
        <li v-for="upload in uploads" :key="upload.key" class="flex items-center gap-3 px-4 py-3">
          <LoaderCircle
            v-if="upload.state === 'waiting' || upload.state === 'sending'"
            class="size-[1.125rem] shrink-0 text-steel motion-safe:animate-spin"
            aria-hidden="true"
          />
          <CircleCheck
            v-else-if="upload.state === 'added'"
            class="size-[1.125rem] shrink-0 text-success"
            aria-hidden="true"
          />
          <Copy
            v-else-if="upload.state === 'duplicate'"
            class="size-[1.125rem] shrink-0 text-steel"
            aria-hidden="true"
          />
          <CircleAlert v-else class="size-[1.125rem] shrink-0 text-danger" aria-hidden="true" />
          <div class="min-w-0 flex-1">
            <p class="truncate text-[0.9375rem] font-medium">{{ upload.name }}</p>
            <p class="text-sm text-muted">
              {{
                upload.state === "failed" && upload.message
                  ? upload.message
                  : STATE_TEXT[upload.state]
              }}
            </p>
          </div>
          <span class="figures hidden font-mono text-sm text-muted sm:block">{{
            formatBytes(upload.size)
          }}</span>
          <RouterLink
            v-if="upload.documentId"
            :to="`/documents/${upload.documentId}`"
            class="text-sm font-semibold text-primary underline-offset-4 hover:underline"
            >Open<span class="sr-only"> {{ upload.name }}</span></RouterLink
          >
        </li>
      </ul>
    </div>
    <PhotoReview :file="reviewing" @use="reviewed" @cancel="reviewed(null)" />
  </section>
</template>
