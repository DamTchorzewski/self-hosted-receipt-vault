<script setup lang="ts">
/**
 * The signed-in person's reminders: where they go (Apprise URLs), when (days before, a time of day in their own time
 * zone, quiet hours), what about, and the log of what was sent. Nobody else sees any of it.
 */
import { CircleAlert, CircleCheck, Send, Trash2 } from "lucide-vue-next";
import { computed, reactive, ref, watch } from "vue";
import { problemMessage } from "@/api/client";
import {
  useAddChannel,
  useChannels,
  useDeleteChannel,
  useDeliveries,
  useNotificationSettings,
  useSaveNotificationSettings,
  useTestChannel,
} from "@/api/notifications";
import type { CoverageKind } from "@/api/warranties";
import SettingsSection from "@/components/SettingsSection.vue";
import Button from "@/components/ui/Button.vue";
import FormError from "@/components/ui/FormError.vue";
import SelectField from "@/components/ui/SelectField.vue";
import TextField from "@/components/ui/TextField.vue";
import { CHANNEL_KINDS, channelUrl, type ChannelKind } from "@/lib/channels";
import { formatIsoDate } from "@/lib/extraction";
import { COVERAGE_KIND_OPTIONS } from "@/lib/warranties";

const settings = useNotificationSettings();
const save = useSaveNotificationSettings();
const channels = useChannels();
const addChannel = useAddChannel();
const deleteChannel = useDeleteChannel();
const testChannel = useTestChannel();
const deliveries = useDeliveries();

const DAY_CHOICES = [60, 30, 14, 7, 3, 1, 0];
const browserZone = Intl.DateTimeFormat().resolvedOptions().timeZone;
const zones = (() => {
  const list =
    typeof Intl.supportedValuesOf === "function" ? Intl.supportedValuesOf("timeZone") : [];
  const all = new Set([...list, browserZone, "UTC"]);
  return [...all].sort().map((z) => ({ value: z, label: z.replaceAll("_", " ") }));
})();

const draft = reactive({
  enabled: true,
  zone: browserZone,
  remindAt: "09:00",
  daysBefore: [30, 7, 1] as number[],
  kinds: [] as CoverageKind[],
  quiet: false,
  quietFrom: "22:00",
  quietTo: "07:00",
});
const saved = ref(false);
const error = ref("");

watch(
  () => settings.data.value,
  (s) => {
    if (!s) return;
    Object.assign(draft, {
      enabled: s.enabled,
      zone: s.zone,
      remindAt: s.remindAt,
      daysBefore: [...s.daysBefore],
      kinds: [...s.kinds],
      quiet: s.quietFrom != null,
      quietFrom: s.quietFrom ?? "22:00",
      quietTo: s.quietTo ?? "07:00",
    });
  },
  { immediate: true },
);

function toggle<T>(list: T[], value: T): void {
  const at = list.indexOf(value);
  if (at >= 0) list.splice(at, 1);
  else list.push(value);
}

async function submit(): Promise<void> {
  error.value = "";
  saved.value = false;
  try {
    await save.mutateAsync({
      enabled: draft.enabled,
      zone: draft.zone,
      remindAt: draft.remindAt,
      daysBefore: [...draft.daysBefore].sort((a, b) => b - a),
      kinds: draft.kinds,
      quietFrom: draft.quiet ? draft.quietFrom : undefined,
      quietTo: draft.quiet ? draft.quietTo : undefined,
    });
    saved.value = true;
  } catch (e) {
    error.value = problemMessage(e);
  }
}

// --- channels ---

const channel = reactive<{ name: string; kind: ChannelKind }>({ name: "", kind: "telegram" });
const fields = reactive<Record<string, string>>({});
const kindFields = computed(
  () => CHANNEL_KINDS.find((k) => k.value === channel.kind)?.fields ?? [],
);
const kindOptions = CHANNEL_KINDS.map(({ value, label }) => ({ value, label }));
const channelError = ref("");
const tests = ref<Record<string, { sent: boolean; error?: string | null }>>({});

async function add(): Promise<void> {
  channelError.value = "";
  const built = channelUrl(channel.kind, fields);
  if ("error" in built) {
    channelError.value = built.error;
    return;
  }
  try {
    await addChannel.mutateAsync({ name: channel.name.trim(), url: built.url });
    channel.name = "";
    for (const key of Object.keys(fields)) delete fields[key];
  } catch (e) {
    channelError.value = problemMessage(e);
  }
}

async function test(id: string): Promise<void> {
  try {
    tests.value = { ...tests.value, [id]: await testChannel.mutateAsync(id) };
  } catch (e) {
    tests.value = { ...tests.value, [id]: { sent: false, error: problemMessage(e) } };
  }
  void deliveries.refetch();
}

const STATUS = {
  SENT: { label: "Sent", class: "text-success", icon: CircleCheck },
  FAILED: { label: "Will try again", class: "text-warning", icon: CircleAlert },
  GAVE_UP: { label: "Not delivered", class: "text-danger", icon: CircleAlert },
} as const;
const when = (iso: string) =>
  new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(
    new Date(iso),
  );
const sending = computed(() => settings.data.value?.sending ?? true);
</script>

<template>
  <SettingsSection
    id="reminders"
    title="Reminders"
    lead="Before a warranty, insurance or inspection ends, a message goes to your channels: e-mail, Telegram, Discord, Gotify, ntfy or any of Apprise's services. These settings are yours alone."
  >
    <p
      v-if="!sending"
      class="mb-5 flex gap-2 rounded-control border border-warning/60 p-3 text-sm"
      role="status"
    >
      <CircleAlert class="mt-0.5 size-4 shrink-0 text-warning" aria-hidden="true" />
      This server has no Apprise service set up, so nothing is sent yet. Its administrator sets
      OWNLEDGER_APPRISE_URL (docs/configuration.md).
    </p>

    <!-- channels -->
    <h3 class="text-base font-bold">Channels</h3>
    <p class="mt-1 text-sm text-muted">
      Pick a service and fill in what it asks for; any other of Apprise's 90+ services takes its URL
      from the
      <a
        href="https://github.com/caronc/apprise/wiki"
        target="_blank"
        rel="noopener noreferrer"
        class="font-semibold text-primary underline-offset-4 hover:underline"
        >Apprise wiki</a
      >. Tokens and passwords are kept on this server and never shown again.
    </p>
    <FormError :message="channelError || null" class="mt-3" />
    <form class="mt-4 grid gap-4" aria-label="Add a channel" @submit.prevent="add">
      <div class="grid items-start gap-4 sm:grid-cols-2">
        <TextField v-model="channel.name" label="Name" :maxlength="100" />
        <SelectField v-model="channel.kind" label="Service" :options="kindOptions" />
      </div>
      <div class="grid items-start gap-4 sm:grid-cols-2">
        <TextField
          v-for="f in kindFields"
          :key="`${channel.kind}-${f.key}`"
          :model-value="fields[f.key] ?? ''"
          :label="f.label"
          :type="f.type ?? 'text'"
          :hint="f.hint"
          :required="!f.optional"
          :maxlength="2000"
          autocomplete="off"
          @update:model-value="(v: string) => (fields[f.key] = v)"
        />
      </div>
      <div>
        <Button type="submit" variant="secondary" :busy="addChannel.isPending.value"
          >Add channel</Button
        >
      </div>
    </form>
    <ul
      v-if="channels.data.value?.length"
      class="mt-5 divide-y divide-border border-y border-border"
      aria-label="Your channels"
    >
      <li
        v-for="c in channels.data.value"
        :key="c.id"
        class="flex flex-wrap items-center justify-between gap-3 py-3 text-sm"
      >
        <div class="min-w-0">
          <p class="font-semibold">{{ c.name }}</p>
          <p class="font-mono text-muted">{{ c.scheme }}://…</p>
          <p
            v-if="tests[c.id]"
            class="mt-1 inline-flex items-center gap-1.5"
            :class="tests[c.id]?.sent ? 'text-success' : 'text-danger'"
            role="status"
          >
            <component
              :is="tests[c.id]?.sent ? CircleCheck : CircleAlert"
              class="size-4"
              aria-hidden="true"
            />
            {{ tests[c.id]?.sent ? "The test message was sent." : tests[c.id]?.error }}
          </p>
        </div>
        <div class="flex gap-1">
          <Button variant="quiet" :aria-label="`Send a test to ${c.name}`" @click="test(c.id)">
            <Send class="size-4" aria-hidden="true" /> Test
          </Button>
          <button
            type="button"
            class="grid size-10 place-items-center rounded-control text-muted hover:bg-raised hover:text-danger"
            :aria-label="`Remove ${c.name}`"
            @click="deleteChannel.mutateAsync(c.id).catch(() => {})"
          >
            <Trash2 class="size-4" aria-hidden="true" />
          </button>
        </div>
      </li>
    </ul>

    <!-- when and what -->
    <form class="mt-8 grid gap-5" aria-label="When to remind you" @submit.prevent="submit">
      <h3 class="text-base font-bold">When and what</h3>
      <FormError :message="error || null" />
      <label class="flex items-center gap-3 text-[0.9375rem]">
        <input v-model="draft.enabled" type="checkbox" class="size-5 accent-primary" />
        Send me reminders
      </label>
      <div class="grid items-start gap-4 sm:grid-cols-2">
        <TextField v-model="draft.remindAt" type="time" label="At" hint="Your local time." />
        <SelectField v-model="draft.zone" label="Time zone" :options="zones" />
      </div>
      <fieldset>
        <legend class="text-sm font-semibold">Days before</legend>
        <div class="mt-2 flex flex-wrap gap-2">
          <label
            v-for="days in DAY_CHOICES"
            :key="days"
            class="inline-flex h-9 cursor-pointer items-center gap-2 rounded-full border px-3 text-sm has-[:checked]:border-primary has-[:checked]:bg-primary-wash has-[:focus-visible]:outline-2 has-[:focus-visible]:outline-primary"
            :class="draft.daysBefore.includes(days) ? 'border-primary' : 'border-border-strong'"
          >
            <input
              type="checkbox"
              class="sr-only"
              :checked="draft.daysBefore.includes(days)"
              @change="toggle(draft.daysBefore, days)"
            />
            {{ days === 0 ? "On the day" : days === 1 ? "1 day" : `${days} days` }}
          </label>
        </div>
      </fieldset>
      <fieldset>
        <legend class="text-sm font-semibold">About</legend>
        <div class="mt-2 grid gap-2 sm:grid-cols-2">
          <label
            v-for="kind in COVERAGE_KIND_OPTIONS"
            :key="kind.value"
            class="flex items-center gap-3 text-[0.9375rem]"
          >
            <input
              type="checkbox"
              class="size-5 accent-primary"
              :checked="draft.kinds.includes(kind.value)"
              @change="toggle(draft.kinds, kind.value)"
            />
            {{ kind.label }}
          </label>
        </div>
      </fieldset>
      <div class="grid gap-3">
        <label class="flex items-center gap-3 text-[0.9375rem]">
          <input v-model="draft.quiet" type="checkbox" class="size-5 accent-primary" />
          Quiet hours: nothing arrives in between
        </label>
        <div v-if="draft.quiet" class="grid items-start gap-4 sm:grid-cols-2">
          <TextField v-model="draft.quietFrom" type="time" label="From" />
          <TextField v-model="draft.quietTo" type="time" label="Until" />
        </div>
      </div>
      <div class="flex items-center gap-4">
        <Button type="submit" :busy="save.isPending.value">Save reminders</Button>
        <p v-if="saved" class="text-sm text-success" role="status">Saved.</p>
      </div>
    </form>

    <!-- the log -->
    <h3 class="mt-8 text-base font-bold">Sent lately</h3>
    <ul
      v-if="deliveries.data.value?.length"
      class="mt-3 divide-y divide-border border-y border-border"
      aria-label="Reminders sent lately"
    >
      <li v-for="d in deliveries.data.value" :key="d.id" class="grid gap-1 py-3 text-sm">
        <p class="font-semibold">{{ d.title }}</p>
        <p class="flex flex-wrap items-center gap-x-3 gap-y-1 text-muted">
          <span
            class="inline-flex items-center gap-1 font-semibold"
            :class="STATUS[d.status].class"
          >
            <component :is="STATUS[d.status].icon" class="size-4" aria-hidden="true" />
            {{ STATUS[d.status].label }}
          </span>
          <span>{{ d.channel }}</span>
          <span>{{ when(d.sentAt ?? d.dueAt) }}</span>
          <span>ends {{ formatIsoDate(d.endsOn) }}</span>
        </p>
        <p v-if="d.error && d.status !== 'SENT'" class="text-danger">{{ d.error }}</p>
      </li>
    </ul>
    <p v-else class="mt-2 text-sm text-muted">No reminder has been sent to you yet.</p>
  </SettingsSection>
</template>
