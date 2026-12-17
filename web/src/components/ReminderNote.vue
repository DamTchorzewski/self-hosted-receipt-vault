<script setup lang="ts">
/**
 * Where the signed-in person's reminders go (the concept's "Notifications"), from their real settings and channels:
 * the services named, or plainly that reminders are off or have nowhere to go, with a link to change it.
 */
import { BellOff, BellRing, Send } from "lucide-vue-next";
import { computed } from "vue";
import { RouterLink } from "vue-router";
import { useChannels, useNotificationSettings } from "@/api/notifications";
import { reminderSummary } from "@/lib/channels";

defineProps<{ compact?: boolean }>();

const settings = useNotificationSettings();
const channels = useChannels();
const summary = computed(() =>
  settings.data.value && channels.data.value
    ? reminderSummary(settings.data.value, channels.data.value)
    : undefined,
);
</script>

<template>
  <p
    v-if="summary"
    class="flex items-start gap-2 text-sm"
    :class="summary.state === 'on' ? 'text-text' : 'text-muted'"
    data-testid="reminder-note"
  >
    <Send
      v-if="summary.state === 'on'"
      class="mt-0.5 size-4 shrink-0 text-success"
      aria-hidden="true"
    />
    <BellOff
      v-else-if="summary.state === 'off'"
      class="mt-0.5 size-4 shrink-0"
      aria-hidden="true"
    />
    <BellRing v-else class="mt-0.5 size-4 shrink-0 text-warning" aria-hidden="true" />
    <span :title="compact && summary.short ? summary.text : undefined">
      {{ compact && summary.short ? summary.short : summary.text }}
      <RouterLink
        v-if="!compact || summary.state !== 'on'"
        to="/settings#reminders"
        class="font-semibold text-primary underline-offset-4 hover:underline"
        >{{ summary.state === "on" ? "Change" : "Set up reminders" }}</RouterLink
      >
    </span>
  </p>
</template>
