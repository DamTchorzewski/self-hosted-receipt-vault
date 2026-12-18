<script setup lang="ts">
/**
 * The desktop header's system status, as in the concept: one line, "Active (Local AI online)" with a dot. A click
 * opens the optional parts (OCR, the local AI…), each on, off or with a problem and why, and for the administrator a
 * link to the server log.
 */
import { ChevronDown } from "lucide-vue-next";
import { PopoverContent, PopoverPortal, PopoverRoot, PopoverTrigger } from "reka-ui";
import { computed, ref } from "vue";
import { RouterLink } from "vue-router";
import { useMe } from "@/api/account";
import { useSystemInfo } from "@/api/system";
import { systemState } from "@/lib/capture";

const system = useSystemInfo();
const me = useMe();
const capabilities = computed(() => system.data.value?.capabilities ?? []);
const state = computed(() => {
  const full = systemState(capabilities.value);
  const cut = full.text.indexOf(" (");
  return { ...full, short: cut > 0 ? full.text.slice(0, cut) : full.text };
});
const open = ref(false);

const DOT = { ON: "bg-success", OFF: "bg-muted/60", PROBLEM: "bg-warning" } as const;
const STATE = { ON: "On", OFF: "Off", PROBLEM: "Needs attention" } as const;
</script>

<template>
  <PopoverRoot v-if="system.data.value" v-model:open="open">
    <PopoverTrigger
      type="button"
      class="group flex items-start gap-2 rounded-control px-2 py-1 text-left text-sm leading-tight hover:bg-raised"
      data-testid="system-status"
    >
      <span
        class="mt-1 size-2 shrink-0 rounded-full"
        :class="state.tone === 'ok' ? 'bg-success' : 'bg-warning'"
        aria-hidden="true"
      />
      <!-- Below 1280 px only the state's first word fits ("Active", "Needs attention"); the rest is said to readers -->
      <span class="hidden xl:block">
        <span class="block font-semibold">System status:</span>
        <span class="block" :class="state.tone === 'ok' ? 'text-success' : 'text-warning'">{{
          state.text
        }}</span>
      </span>
      <span
        class="xl:hidden"
        :class="state.tone === 'ok' ? 'text-success' : 'text-warning'"
        :title="`System status: ${state.text}`"
        >{{ state.short }}<span class="sr-only">: system status, {{ state.text }}</span></span
      >
      <ChevronDown
        class="mt-1 size-3.5 text-muted transition-transform group-aria-expanded:rotate-180"
        aria-hidden="true"
      />
    </PopoverTrigger>
    <PopoverPortal>
      <PopoverContent
        side="bottom"
        align="end"
        :side-offset="8"
        class="z-50 w-80 rounded-panel border border-border-strong bg-raised p-2 text-sm text-text shadow-lg"
        aria-label="Optional parts"
      >
        <ul class="grid gap-1">
          <li v-for="capability in capabilities" :key="capability.id" class="rounded-control p-2">
            <p class="flex items-center gap-2 font-semibold">
              <span class="size-2 rounded-full" :class="DOT[capability.state]" aria-hidden="true" />
              {{ capability.label }}
              <span class="ml-auto text-xs font-normal text-muted">{{
                STATE[capability.state]
              }}</span>
            </p>
            <p class="mt-0.5 pl-4 text-muted">{{ capability.detail }}</p>
          </li>
        </ul>
        <RouterLink
          v-if="me.data.value?.instanceAdmin"
          to="/system"
          class="mt-1 block rounded-control border-t border-border px-2 pt-2 pb-1 font-semibold text-primary underline-offset-4 hover:underline"
          @click="open = false"
          >System and logs</RouterLink
        >
      </PopoverContent>
    </PopoverPortal>
  </PopoverRoot>
</template>
