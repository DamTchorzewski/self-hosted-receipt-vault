<script setup lang="ts">
/**
 * The phone's account sheet, opened from the avatar in its header: who is signed in, the space, the sections that are
 * not in the tab bar (inbox, search, system, settings), the theme and signing out.
 */
import { ChevronRight, LogOut, Moon, Sun, X } from "lucide-vue-next";
import {
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from "reka-ui";
import { computed } from "vue";
import { RouterLink } from "vue-router";
import type { Me } from "@/api/account";
import SpaceSwitcher from "@/components/SpaceSwitcher.vue";
import { NAVIGATION, TABS } from "@/lib/navigation";
import { theme, toggleTheme } from "@/lib/theme";

const open = defineModel<boolean>("open", { required: true });
const props = defineProps<{ me: Me; version?: string }>();
const emit = defineEmits<{ signOut: [] }>();

const more = computed(() =>
  NAVIGATION.filter(
    (entry) =>
      !TABS.includes(entry) &&
      (!entry.admin || props.me.instanceAdmin) &&
      entry.name !== "overview",
  ),
);
</script>

<template>
  <DialogRoot v-model:open="open">
    <DialogPortal>
      <DialogOverlay class="fixed inset-0 z-50 bg-black/55" />
      <DialogContent
        class="fixed inset-x-0 bottom-0 z-50 max-h-[85dvh] overflow-y-auto rounded-t-[1.25rem] border-t border-border-strong bg-surface px-4 pb-[calc(env(safe-area-inset-bottom)+1rem)] pt-3 text-text"
      >
        <div class="mx-auto mb-3 h-1 w-10 rounded-full bg-border-strong" aria-hidden="true" />
        <div class="flex items-start justify-between gap-3">
          <div class="min-w-0">
            <DialogTitle class="truncate text-lg font-bold">{{ me.displayName }}</DialogTitle>
            <DialogDescription class="truncate text-sm text-muted">
              {{ me.email }}<template v-if="version"> · OwnLedger v{{ version }}</template>
            </DialogDescription>
          </div>
          <DialogClose
            class="grid size-10 shrink-0 place-items-center rounded-control text-muted hover:bg-raised hover:text-text"
            aria-label="Close"
          >
            <X class="size-5" aria-hidden="true" />
          </DialogClose>
        </div>
        <div class="mt-4"><SpaceSwitcher /></div>
        <nav class="mt-4" aria-label="More sections">
          <ul class="divide-y divide-border overflow-hidden rounded-panel border border-border">
            <li v-for="entry in more" :key="entry.name">
              <RouterLink
                :to="entry.path"
                class="flex min-h-12 items-center gap-3 px-4 text-[0.9375rem] hover:bg-raised"
                @click="open = false"
              >
                <component :is="entry.icon" class="size-5 text-muted" aria-hidden="true" />
                <span class="flex-1">{{ entry.label }}</span>
                <ChevronRight class="size-4 text-muted" aria-hidden="true" />
              </RouterLink>
            </li>
          </ul>
        </nav>
        <div class="mt-4 grid grid-cols-2 gap-3">
          <button
            type="button"
            class="inline-flex min-h-12 items-center justify-center gap-2 rounded-control border border-border-strong text-[0.9375rem] font-semibold hover:bg-raised"
            @click="toggleTheme"
          >
            <Sun v-if="theme === 'dark'" class="size-[1.125rem]" aria-hidden="true" />
            <Moon v-else class="size-[1.125rem]" aria-hidden="true" />
            {{ theme === "dark" ? "Use the light theme" : "Use the dark theme" }}
          </button>
          <button
            type="button"
            class="inline-flex min-h-12 items-center justify-center gap-2 rounded-control border border-border-strong text-[0.9375rem] font-semibold hover:bg-raised"
            @click="emit('signOut')"
          >
            <LogOut class="size-[1.125rem]" aria-hidden="true" />
            Sign out
          </button>
        </div>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
