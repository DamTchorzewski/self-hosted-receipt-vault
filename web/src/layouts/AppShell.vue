<script setup lang="ts">
import { LogOut } from "lucide-vue-next";
import { RouterLink, RouterView, useRouter } from "vue-router";
import SpaceSwitcher from "@/components/SpaceSwitcher.vue";
import ThemeToggle from "@/components/ThemeToggle.vue";
import Wordmark from "@/components/Wordmark.vue";
import { useMe, useSignOut } from "@/api/account";
import { useSystemInfo } from "@/api/system";
import { NAVIGATION } from "@/lib/navigation";

const system = useSystemInfo();
const me = useMe();
const signOut = useSignOut();
const router = useRouter();
const primary = NAVIGATION.filter((entry) => entry.primary);

async function leave() {
  await signOut.mutateAsync().catch(() => {});
  await router.replace("/sign-in");
}
</script>

<template>
  <div class="min-h-dvh lg:grid lg:grid-cols-[15rem_1fr]">
    <a
      href="#main"
      class="sr-only z-50 rounded-control bg-paper px-3 py-2 focus:not-sr-only focus:fixed focus:left-3 focus:top-3"
      >Skip to content</a
    >

    <!-- Desktop: the sidebar sits on the archival board, the page is a sheet of paper on it. -->
    <aside class="hidden lg:sticky lg:top-0 lg:flex lg:h-dvh lg:flex-col lg:px-4 lg:py-5">
      <RouterLink to="/" class="rounded-control px-2 py-1"><Wordmark /></RouterLink>

      <div class="mt-6 px-2"><SpaceSwitcher /></div>

      <nav class="mt-6" aria-label="Sections">
        <ul class="space-y-0.5">
          <li v-for="entry in NAVIGATION" :key="entry.name">
            <RouterLink
              :to="entry.path"
              class="group flex items-center gap-3 rounded-control px-2.5 py-2 text-[0.9375rem] text-ink-soft transition-colors hover:bg-board-edge/50 hover:text-ink aria-[current=page]:bg-paper aria-[current=page]:font-semibold aria-[current=page]:text-ink aria-[current=page]:shadow-[var(--shadow-sheet)]"
            >
              <component :is="entry.icon" class="size-[1.125rem] shrink-0" aria-hidden="true" />
              {{ entry.label }}
            </RouterLink>
          </li>
        </ul>
      </nav>

      <div v-if="me.data.value" class="mt-auto border-t border-board-edge px-2 pt-3">
        <p class="truncate text-sm font-semibold text-ink">{{ me.data.value.displayName }}</p>
        <p class="truncate text-xs text-ink-soft">{{ me.data.value.email }}</p>
      </div>
      <div
        class="flex items-center justify-between px-2 pt-2 text-xs text-ink-soft"
        :class="{ 'mt-auto': !me.data.value }"
      >
        <span class="figures">{{ system.data.value ? `v${system.data.value.version}` : "" }}</span>
        <span class="flex items-center">
          <ThemeToggle />
          <button
            v-if="me.data.value"
            type="button"
            class="inline-flex size-9 items-center justify-center rounded-control text-ink-soft transition-colors hover:bg-board-edge/60 hover:text-ink"
            aria-label="Sign out"
            @click="leave"
          >
            <LogOut class="size-[1.125rem]" aria-hidden="true" />
          </button>
        </span>
      </div>
    </aside>

    <!-- Phone and tablet: a top bar and a bottom bar with the four main sections. -->
    <header class="flex items-center justify-between px-4 pb-2 pt-3 lg:hidden">
      <RouterLink to="/" class="rounded-control"><Wordmark /></RouterLink>
      <span class="flex items-center">
        <ThemeToggle />
        <button
          v-if="me.data.value"
          type="button"
          class="inline-flex size-9 items-center justify-center rounded-control text-ink-soft hover:text-ink"
          aria-label="Sign out"
          @click="leave"
        >
          <LogOut class="size-[1.125rem]" aria-hidden="true" />
        </button>
      </span>
    </header>
    <div class="px-4 pb-2 lg:hidden"><SpaceSwitcher /></div>

    <main
      id="main"
      class="min-h-[calc(100dvh-4rem)] bg-paper px-5 pb-28 pt-7 shadow-[var(--shadow-sheet)] sm:px-8 lg:my-3 lg:mr-3 lg:min-h-[calc(100dvh-1.5rem)] lg:rounded-sheet lg:px-12 lg:pb-12 lg:pt-10"
    >
      <RouterView />
    </main>

    <nav
      class="fixed inset-x-0 bottom-0 z-40 border-t border-board-edge bg-board/95 pb-[env(safe-area-inset-bottom)] backdrop-blur lg:hidden"
      aria-label="Sections"
    >
      <ul class="grid grid-cols-4">
        <li v-for="entry in primary" :key="entry.name">
          <RouterLink
            :to="entry.path"
            class="flex flex-col items-center gap-1 py-2.5 text-[0.75rem] text-ink-soft aria-[current=page]:font-semibold aria-[current=page]:text-carbon"
          >
            <component :is="entry.icon" class="size-5" aria-hidden="true" />
            {{ entry.label }}
          </RouterLink>
        </li>
      </ul>
    </nav>
  </div>
</template>
