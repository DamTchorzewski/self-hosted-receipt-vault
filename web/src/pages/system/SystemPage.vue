<script setup lang="ts">
/**
 * The state of the server: its version, when it started, each optional part (OCR, local AI, reminders, search by
 * meaning) and why it is on or off, then the latest lines of its own log, the same lines `docker compose logs app`
 * prints. The log is for the administrator of the instance; it follows new lines every few seconds while open.
 */
import { CircleAlert, CircleCheck, CircleMinus, Download, Pause, Play } from "lucide-vue-next";
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { useMe } from "@/api/account";
import { ApiProblem, problemMessage } from "@/api/client";
import {
  fetchServerLog,
  useSystemInfo,
  type LogLevel,
  type LogLine,
  type ServerLog,
} from "@/api/system";
import EmptyState from "@/components/EmptyState.vue";
import PageHeader from "@/components/PageHeader.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import SelectField from "@/components/ui/SelectField.vue";
import TextField from "@/components/ui/TextField.vue";
import { formatDate } from "@/lib/documents";

const system = useSystemInfo();
const me = useMe();
const admin = computed(() => me.data.value?.instanceAdmin === true);

const STATE = {
  ON: { icon: CircleCheck, text: "On", tone: "text-success" },
  OFF: { icon: CircleMinus, text: "Off", tone: "text-muted" },
  PROBLEM: { icon: CircleAlert, text: "Needs attention", tone: "text-warning" },
} as const;

const LEVELS: { value: LogLevel; label: string }[] = [
  { value: "ERROR", label: "Errors only" },
  { value: "WARN", label: "Warnings and errors" },
  { value: "INFO", label: "Information and above" },
  { value: "DEBUG", label: "Everything, with details" },
];
const LEVEL_TONE: Record<string, string> = {
  ERROR: "text-danger",
  WARN: "text-warning",
  INFO: "text-steel",
  DEBUG: "text-muted",
  TRACE: "text-muted",
};
const KEEP = 1000;

const level = ref<LogLevel>("INFO");
const contains = ref("");
const following = ref(true);
const lines = ref<LogLine[]>([]);
const log = ref<ServerLog>();
const failure = ref("");
const loading = ref(false);
let timer: ReturnType<typeof setInterval> | undefined;
let typing: ReturnType<typeof setTimeout> | undefined;
let generation = 0;

/** Loads the log from scratch (`fresh`) or the lines after the newest one shown. */
async function load(fresh: boolean): Promise<void> {
  if (!admin.value) return;
  const asked = fresh ? ++generation : generation;
  const after = fresh ? 0 : (lines.value.at(-1)?.seq ?? 0);
  loading.value = fresh;
  try {
    const answer = await fetchServerLog({
      level: level.value,
      contains: contains.value.trim() || undefined,
      after: after || undefined,
      limit: fresh ? 300 : KEEP,
    });
    if (asked !== generation) return;
    log.value = answer;
    lines.value = fresh ? answer.lines : [...lines.value, ...answer.lines].slice(-KEEP);
    failure.value = "";
  } catch (error) {
    if (asked !== generation) return;
    failure.value =
      error instanceof ApiProblem ? problemMessage(error) : "The server did not answer.";
  } finally {
    if (asked === generation) loading.value = false;
  }
}

function follow(): void {
  clearInterval(timer);
  timer = undefined;
  if (following.value && admin.value)
    timer = setInterval(() => {
      if (globalThis.document.visibilityState === "visible") void load(false);
    }, 4000);
}

watch(
  admin,
  (yes) => {
    if (yes) void load(true);
    follow();
  },
  { immediate: true },
);
watch(level, () => void load(true));
watch(contains, () => {
  clearTimeout(typing);
  typing = setTimeout(() => void load(true), 300);
});
watch(following, follow);
onBeforeUnmount(() => {
  clearInterval(timer);
  clearTimeout(typing);
});

const time = (iso: string) =>
  new Date(iso).toLocaleTimeString(undefined, {
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
  });

function download(): void {
  const text = lines.value
    .map(
      (l) =>
        `${l.at} ${l.level.padEnd(5)} [${l.thread}] ${l.logger}: ${l.message}${l.error ? `\n    ${l.error}` : ""}`,
    )
    .join("\n");
  const url = URL.createObjectURL(new Blob([`${text}\n`], { type: "text/plain" }));
  const link = Object.assign(globalThis.document.createElement("a"), {
    href: url,
    download: `ownledger-log-${new Date().toISOString().slice(0, 19).replaceAll(":", "-")}.txt`,
  });
  link.click();
  URL.revokeObjectURL(url);
}
</script>

<template>
  <PageHeader
    title="System and logs"
    lead="Whether each part of this server works, and the latest lines of its log."
  />

  <section aria-labelledby="parts-title">
    <h2 id="parts-title" class="mb-3 text-lg font-bold">Parts</h2>
    <ul class="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
      <li
        v-if="system.data.value"
        class="grid-texture rounded-panel border border-border bg-surface p-4"
      >
        <p class="text-sm text-muted">OwnLedger</p>
        <p class="figures mt-1 font-mono text-lg font-semibold">v{{ system.data.value.version }}</p>
        <p v-if="log" class="mt-1 text-sm text-muted">
          Running since {{ formatDate(log.startedAt) }}, {{ time(log.startedAt) }}.
        </p>
      </li>
      <li
        v-for="capability in system.data.value?.capabilities ?? []"
        :key="capability.id"
        class="rounded-panel border border-border bg-surface p-4"
      >
        <div class="flex items-center justify-between gap-3">
          <p class="font-semibold">{{ capability.label }}</p>
          <span
            class="inline-flex items-center gap-1.5 text-sm font-semibold"
            :class="STATE[capability.state].tone"
          >
            <component :is="STATE[capability.state].icon" class="size-4" aria-hidden="true" />
            {{ STATE[capability.state].text }}
          </span>
        </div>
        <p class="mt-1.5 text-sm text-muted">{{ capability.detail }}</p>
      </li>
    </ul>
  </section>

  <section class="mt-10" aria-labelledby="log-title">
    <div class="mb-3 flex flex-wrap items-end justify-between gap-3">
      <div>
        <h2 id="log-title" class="text-lg font-bold">Server log</h2>
        <p class="text-sm text-muted">
          What this server wrote since it started, newest at the bottom; the last
          {{ log?.kept ?? KEEP }} lines are kept.
        </p>
      </div>
      <div v-if="admin" class="flex flex-wrap gap-2">
        <Button variant="secondary" :aria-pressed="following" @click="following = !following">
          <Pause v-if="following" class="size-[1.125rem]" aria-hidden="true" />
          <Play v-else class="size-[1.125rem]" aria-hidden="true" />
          {{ following ? "Pause" : "Follow" }}
        </Button>
        <Button variant="secondary" :disabled="!lines.length" @click="download">
          <Download class="size-[1.125rem]" aria-hidden="true" />
          Download
        </Button>
      </div>
    </div>

    <EmptyState
      v-if="me.data.value && !admin"
      title="Only the administrator reads the log"
      body="The log can name files, people and errors of every space on this server, so only the account that set the server up sees it."
    />

    <template v-else-if="admin">
      <div class="mb-3 grid gap-3 sm:grid-cols-[16rem_minmax(0,1fr)]">
        <SelectField v-model="level" label="Show" :options="LEVELS" />
        <TextField
          v-model="contains"
          label="Lines with"
          :required="false"
          hint="A word from the message or the part that wrote it, such as OCR."
          :maxlength="100"
        />
      </div>
      <FormError v-if="failure" :message="failure" />
      <div
        class="max-h-[32rem] overflow-auto rounded-panel border border-border bg-surface font-mono text-[0.8125rem] leading-relaxed"
        role="log"
        aria-label="Server log"
        tabindex="0"
        data-testid="server-log"
      >
        <p v-if="loading && !lines.length" class="p-4 text-muted">Reading the log…</p>
        <p v-else-if="!lines.length" class="p-4 text-muted">No lines match.</p>
        <ol v-else class="divide-y divide-border">
          <li
            v-for="line in lines"
            :key="line.seq"
            class="grid gap-x-3 px-4 py-1.5 sm:grid-cols-[6rem_3.5rem_minmax(0,1fr)]"
          >
            <time class="tabular-nums text-muted" :datetime="line.at">{{ time(line.at) }}</time>
            <span class="font-semibold" :class="LEVEL_TONE[line.level]">{{ line.level }}</span>
            <div class="min-w-0">
              <span class="mr-2 text-muted">{{ line.logger }}</span>
              <span class="break-words">{{ line.message }}</span>
              <p v-if="line.error" class="break-words text-danger">{{ line.error }}</p>
            </div>
          </li>
        </ol>
      </div>
    </template>
  </section>
</template>
