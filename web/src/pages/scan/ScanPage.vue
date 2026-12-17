<script setup lang="ts">
/**
 * The phone's scan, full screen as in the phone concept. The back camera fills the screen under lime corner marks and
 * a moving scan line, with the torch when the device has one; where the camera cannot be opened the system camera
 * takes the photo instead. The photo is straightened, sent, and read while "Scanning receipt…" shows over it; then a
 * sheet shows what was read and by what, with "Save to vault" (confirm the details as read) or a way to check them on
 * the document page first.
 */
import {
  Camera as CameraIcon,
  FileCheck2,
  Flashlight,
  FlashlightOff,
  Image as ImageIcon,
  LoaderCircle,
  X,
} from "lucide-vue-next";
import { computed, onBeforeUnmount, onMounted, ref, shallowRef, watch } from "vue";
import { RouterLink, useRouter } from "vue-router";
import { useMe } from "@/api/account";
import { useDocument, useUploads } from "@/api/documents";
import { useConfirmExtraction, useExtraction } from "@/api/extraction";
import PhotoReview from "@/components/documents/PhotoReview.vue";
import ConfidenceBadge from "@/components/extraction/ConfidenceBadge.vue";
import { closeCamera, openCamera, setTorch, takePicture, type Camera } from "@/lib/camera";
import { confirmAsRead, formatIsoDate } from "@/lib/extraction";
import { plusMonths } from "@/lib/warranties";
import { useCurrentSpace } from "@/lib/space";

const router = useRouter();
const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const spaceId = computed(() => space.value?.id);
const mayAdd = computed(() => space.value !== undefined && space.value.role !== "VIEWER");

type Step = "camera" | "review" | "reading" | "result";
const step = ref<Step>("camera");
const camera = shallowRef<Camera | null>(null);
const opening = ref(true);
const torchOn = ref(false);
const video = ref<HTMLVideoElement>();
const photo = ref<File | null>(null);
const photoUrl = ref<string>();

async function start(): Promise<void> {
  opening.value = true;
  camera.value = await openCamera();
  opening.value = false;
  if (video.value && camera.value) {
    video.value.srcObject = camera.value.stream;
    await video.value.play().catch(() => {});
  }
}
function stop(): void {
  if (camera.value) closeCamera(camera.value);
  camera.value = null;
  torchOn.value = false;
}
onMounted(() => {
  if (mayAdd.value || !me.data.value) void start();
});
watch(video, (element) => {
  if (element && camera.value) {
    element.srcObject = camera.value.stream;
    void element.play().catch(() => {});
  }
});
onBeforeUnmount(() => {
  stop();
  if (photoUrl.value) URL.revokeObjectURL(photoUrl.value);
});

async function toggleTorch(): Promise<void> {
  if (!camera.value) return;
  if (await setTorch(camera.value.track, !torchOn.value)) torchOn.value = !torchOn.value;
}

function review(file: File): void {
  stop();
  photo.value = file;
  step.value = "review";
}
async function shoot(): Promise<void> {
  if (!video.value) return;
  const file = await takePicture(video.value);
  if (file) review(file);
}
function picked(event: Event): void {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  input.value = "";
  if (file) review(file);
}
function again(): void {
  photo.value = null;
  step.value = "camera";
  void start();
}

// --- sending and reading ---

const { uploads, add } = useUploads(spaceId);
const upload = computed(() => uploads[uploads.length - 1]);
const documentId = computed(() => upload.value?.documentId ?? "");
/** Sent, or already in the space: either way there is a document to show the details of. */
const sent = computed(() => upload.value?.state === "added" || upload.value?.state === "duplicate");
const duplicate = computed(() => upload.value?.state === "duplicate");
const document = useDocument(
  computed(() => (sent.value ? spaceId.value : undefined)),
  documentId,
);
const read = computed(() => document.data.value?.status === "READY");
/** The details are read just after the document; they are waited for this long before giving up. */
const DETAILS_WAIT_MS = 90_000;
const gaveUp = ref(false);
let giveUp: ReturnType<typeof setTimeout> | undefined;
watch(read, (value) => {
  if (value) giveUp = setTimeout(() => (gaveUp.value = true), DETAILS_WAIT_MS);
});
onBeforeUnmount(() => clearTimeout(giveUp));
const extraction = useExtraction(
  computed(() => (read.value ? spaceId.value : undefined)),
  documentId,
  (current) => current === undefined && !gaveUp.value,
);
const view = computed(() => extraction.data.value);
const fields = computed(() => view.value?.fields);
const confirm = useConfirmExtraction(spaceId, documentId);

function send(file: File): void {
  photo.value = null;
  if (photoUrl.value) URL.revokeObjectURL(photoUrl.value);
  photoUrl.value = URL.createObjectURL(file);
  step.value = "reading";
  add([file]);
}

/** What went wrong on the way, in words; undefined while all is well. */
const problem = computed(() => {
  const state = upload.value?.state;
  if (state === "failed") return upload.value?.message ?? "The photo could not be sent.";
  if (document.data.value?.status === "FAILED") return "The receipt could not be read.";
  if (gaveUp.value && !extraction.data.value) return "No details could be read from it.";
  return undefined;
});
watch(view, (value) => {
  if (value && step.value === "reading") step.value = "result";
});

const engine = computed(() =>
  view.value?.method === "RULES_AND_AI" ? (view.value.model ?? "Local AI") : "Rules",
);
const amount = computed(() => {
  const f = fields.value;
  if (!f?.total?.value) return "–";
  return f.currency?.value ? `${f.total.value} ${f.currency.value}` : f.total.value;
});
const warranty = computed(() => {
  const months = Number(fields.value?.warrantyMonths?.value);
  if (!Number.isFinite(months) || months <= 0) return "–";
  const bought = fields.value?.date?.value;
  return bought
    ? `${months} months (ends ${formatIsoDate(plusMonths(bought, months))})`
    : `${months} months`;
});

async function save(): Promise<void> {
  if (!fields.value) return;
  if (view.value?.status !== "CONFIRMED") await confirm.mutateAsync(confirmAsRead(fields.value));
  await router.replace(`/documents/${documentId.value}`);
}

function close(): void {
  if (window.history.state?.back) router.back();
  else void router.push("/");
}
</script>

<template>
  <div class="fixed inset-0 z-50 overflow-hidden bg-black text-white" data-testid="scan-page">
    <h1 class="sr-only">Scan receipt</h1>

    <!-- What is on screen: the live camera, or the photo being read -->
    <video
      v-if="step === 'camera' && camera"
      ref="video"
      class="absolute inset-0 size-full object-cover"
      playsinline
      muted
      aria-label="Camera"
    />
    <img
      v-else-if="photoUrl && step !== 'camera' && step !== 'review'"
      :src="photoUrl"
      alt="The photo being read"
      class="absolute inset-x-0 top-0 w-full object-contain"
      :class="step === 'result' ? 'h-[32dvh]' : 'h-full'"
    />

    <!-- The scanner's marks -->
    <div
      v-if="step === 'camera' || step === 'reading'"
      class="viewfinder pointer-events-none absolute inset-x-[8%] top-[13%] bottom-[22%]"
      aria-hidden="true"
    >
      <span class="corner tl" />
      <span class="corner tr" />
      <span class="corner bl" />
      <span class="corner br" />
      <span class="scan-line" />
    </div>

    <!-- Top bar: close, what is happening, the torch -->
    <div
      class="absolute inset-x-0 top-0 flex items-center justify-between gap-3 px-4 pt-[calc(env(safe-area-inset-top)+0.75rem)]"
    >
      <button
        type="button"
        class="grid size-11 place-items-center rounded-full bg-black/55 backdrop-blur"
        aria-label="Close the scan"
        @click="close"
      >
        <X class="size-5" aria-hidden="true" />
      </button>
      <p
        v-if="step === 'camera' || step === 'reading'"
        class="flex items-center gap-2 rounded-full border border-white/15 bg-black/60 px-4 py-2 text-sm font-semibold backdrop-blur"
        role="status"
      >
        <LoaderCircle
          v-if="step === 'reading' && !problem"
          class="size-4 animate-spin text-scan"
          aria-hidden="true"
        />
        {{
          step === "reading"
            ? problem
              ? "Not read"
              : upload?.state === "sending"
                ? "Sending the photo…"
                : "Scanning receipt…"
            : "Fit the receipt in the frame"
        }}
      </p>
      <button
        v-if="step === 'camera' && camera?.torch"
        type="button"
        class="grid size-11 place-items-center rounded-full bg-black/55 backdrop-blur"
        :class="{ 'text-scan': torchOn }"
        :aria-pressed="torchOn"
        aria-label="Torch"
        @click="toggleTorch"
      >
        <Flashlight v-if="torchOn" class="size-5" aria-hidden="true" />
        <FlashlightOff v-else class="size-5" aria-hidden="true" />
      </button>
      <span v-else class="size-11" aria-hidden="true" />
    </div>

    <!-- Viewers may look, not add -->
    <div
      v-if="space && !mayAdd"
      class="absolute inset-x-6 top-1/2 -translate-y-1/2 rounded-panel bg-black/70 p-5 text-center"
    >
      <p class="font-semibold">You can view this space, not add to it.</p>
      <RouterLink to="/" class="mt-3 inline-block font-semibold text-scan underline"
        >Back to the overview</RouterLink
      >
    </div>

    <!-- Camera controls -->
    <div
      v-else-if="step === 'camera'"
      class="absolute inset-x-0 bottom-0 grid gap-4 px-6 pb-[calc(env(safe-area-inset-bottom)+1.5rem)]"
    >
      <p
        v-if="!camera && !opening"
        class="mx-auto max-w-xs rounded-panel bg-black/60 px-4 py-3 text-center text-sm"
      >
        The camera cannot be opened in the browser here. Take the photo with your phone's camera
        instead.
      </p>
      <div class="grid grid-cols-3 items-center">
        <label
          class="grid size-12 cursor-pointer place-items-center justify-self-start rounded-full bg-black/55 backdrop-blur focus-within:outline-2 focus-within:outline-scan"
        >
          <ImageIcon class="size-5" aria-hidden="true" />
          <span class="sr-only">Choose a photo</span>
          <input
            type="file"
            accept="image/*"
            class="sr-only"
            data-testid="scan-choose-input"
            @change="picked"
          />
        </label>
        <button
          v-if="camera"
          type="button"
          class="grid size-18 place-items-center justify-self-center rounded-full border-4 border-scan bg-white/10"
          aria-label="Take the photo"
          @click="shoot"
        >
          <span class="size-13 rounded-full bg-scan" aria-hidden="true" />
        </button>
        <label
          v-else-if="!opening"
          class="inline-flex h-13 cursor-pointer items-center gap-2 justify-self-center rounded-full bg-scan px-5 font-semibold whitespace-nowrap text-on-scan focus-within:outline-2 focus-within:outline-offset-2 focus-within:outline-scan"
        >
          <CameraIcon class="size-5" aria-hidden="true" />
          Take a photo
          <input
            type="file"
            accept="image/*"
            capture="environment"
            class="sr-only"
            data-testid="scan-camera-input"
            @change="picked"
          />
        </label>
      </div>
    </div>

    <!-- Something went wrong while sending or reading -->
    <div
      v-else-if="step === 'reading' && problem"
      class="absolute inset-x-0 bottom-0 grid gap-3 rounded-t-[1.25rem] bg-surface px-5 pt-5 pb-[calc(env(safe-area-inset-bottom)+1.25rem)] text-text"
      role="alert"
    >
      <p class="font-semibold">{{ problem }}</p>
      <RouterLink
        v-if="documentId"
        :to="`/documents/${documentId}`"
        class="inline-flex h-12 items-center justify-center rounded-control border border-border-strong font-semibold"
        >Open the document</RouterLink
      >
      <button
        type="button"
        class="inline-flex h-12 items-center justify-center rounded-control bg-primary font-semibold text-on-primary"
        @click="again"
      >
        Scan another
      </button>
    </div>

    <!-- What was read -->
    <section
      v-if="step === 'result' && view && fields"
      class="absolute inset-x-0 bottom-0 max-h-[70dvh] overflow-y-auto rounded-t-[1.25rem] border-t border-border-strong bg-surface px-4 pt-3 pb-[calc(env(safe-area-inset-bottom)+1rem)] text-text"
      aria-labelledby="analysis-title"
    >
      <div class="mx-auto mb-3 h-1 w-10 rounded-full bg-border-strong" aria-hidden="true" />
      <div class="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1">
        <h2 id="analysis-title" class="text-lg font-bold">AI receipt analysis</h2>
        <p class="flex items-center gap-1.5 text-sm text-success">
          <span class="size-2 rounded-full bg-success" aria-hidden="true" />
          {{ engine }} extracted
        </p>
      </div>
      <p v-if="duplicate" class="mt-1 text-sm text-muted">
        This receipt was already in the vault; these are the details kept with it.
      </p>
      <dl class="mt-3 grid grid-cols-2 gap-2">
        <div class="field">
          <dt>Shop</dt>
          <dd class="truncate">{{ fields.vendor?.value || "–" }}</dd>
        </div>
        <div class="field">
          <dt>Date</dt>
          <dd>{{ fields.date?.value ? formatIsoDate(fields.date.value) : "–" }}</dd>
        </div>
        <div class="field">
          <dt>Extracted item</dt>
          <dd class="truncate">{{ fields.product?.value || "–" }}</dd>
        </div>
        <div class="field">
          <dt>Amount</dt>
          <dd class="truncate tabular-nums">{{ amount }}</dd>
        </div>
        <div class="field col-span-2">
          <dt>Detected warranty</dt>
          <dd>{{ warranty }}</dd>
        </div>
        <div class="field col-span-2">
          <dt>Confidence</dt>
          <dd class="flex items-center justify-between gap-3">
            <span>{{
              view.lowest === "HIGH" ? "Every detail read clearly" : "Some details need a look"
            }}</span>
            <ConfidenceBadge
              :confidence="view.lowest"
              reason="The least sure of the details read from this receipt."
            />
          </dd>
        </div>
      </dl>
      <button
        type="button"
        class="mt-4 inline-flex h-13 w-full items-center justify-center gap-2 rounded-control bg-primary text-[1rem] font-semibold text-on-primary disabled:opacity-60"
        :disabled="confirm.isPending.value"
        @click="save"
      >
        <FileCheck2 class="size-5" aria-hidden="true" />
        {{
          confirm.isPending.value
            ? "Saving…"
            : view.status === "CONFIRMED"
              ? "Open in the vault"
              : "Save to vault"
        }}
      </button>
      <p v-if="confirm.isError.value" class="mt-2 text-sm text-danger" role="alert">
        It could not be saved. Try again, or check the details on the document.
      </p>
      <RouterLink
        :to="`/documents/${documentId}`"
        class="mt-2 inline-flex h-11 w-full items-center justify-center rounded-control text-[0.9375rem] font-semibold text-primary"
        >Check or change the details first</RouterLink
      >
    </section>

    <PhotoReview :file="photo" @use="send" @cancel="again" />
  </div>
</template>

<style scoped>
.field {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-control);
  padding: 0.5rem 0.75rem;
  min-width: 0;
}
.field dt {
  font-size: 0.75rem;
  color: var(--color-muted);
}
.field dd {
  font-weight: 600;
}
.corner {
  position: absolute;
  width: 2.25rem;
  height: 2.25rem;
  border: 0 solid var(--color-scan);
  filter: drop-shadow(0 0 6px color-mix(in oklch, var(--color-scan) 60%, transparent));
}
.tl {
  top: 0;
  left: 0;
  border-top-width: 4px;
  border-left-width: 4px;
  border-top-left-radius: 0.5rem;
}
.tr {
  top: 0;
  right: 0;
  border-top-width: 4px;
  border-right-width: 4px;
  border-top-right-radius: 0.5rem;
}
.bl {
  bottom: 0;
  left: 0;
  border-bottom-width: 4px;
  border-left-width: 4px;
  border-bottom-left-radius: 0.5rem;
}
.br {
  bottom: 0;
  right: 0;
  border-bottom-width: 4px;
  border-right-width: 4px;
  border-bottom-right-radius: 0.5rem;
}
.scan-line {
  position: absolute;
  left: -6%;
  right: -6%;
  top: 50%;
  height: 2px;
  background: var(--color-scan);
  box-shadow: 0 0 12px 2px color-mix(in oklch, var(--color-scan) 70%, transparent);
}
@media (prefers-reduced-motion: no-preference) {
  .scan-line {
    animation: sweep 2.6s ease-in-out infinite alternate;
  }
}
@keyframes sweep {
  from {
    top: 6%;
  }
  to {
    top: 94%;
  }
}
</style>
