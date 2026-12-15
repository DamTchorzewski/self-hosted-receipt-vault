<script setup lang="ts">
import { LogOut, ScanLine, Search } from "lucide-vue-next";
import { computed, ref } from "vue";
import { RouterLink, RouterView, useRoute, useRouter } from "vue-router";
import CommandPalette from "@/components/CommandPalette.vue";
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
const route = useRoute();
/** A page below a section (a document under Documents) keeps the section marked. */
const within = (path: string) => path !== "/" && route.path.startsWith(`${path}/`);
const palette = ref(false);
const primary = NAVIGATION.filter((entry) => entry.primary);
const mac = computed(() => /Mac|iPhone|iPad/.test(navigator.userAgent));

async function leave() {
  await signOut.mutateAsync().catch(() => {});
  await router.replace("/sign-in");
}
</script>

<template>
  <div class="min-h-dvh">
    <a
      href="#main"
      class="sr-only z-50 rounded-control bg-surface px-3 py-2 focus:not-sr-only focus:fixed focus:left-3 focus:top-3"
      >Skip to content</a
    >

    <header
      class="sticky top-0 z-40 flex h-16 items-center gap-3 border-b border-border bg-bg/90 px-4 backdrop-blur sm:px-6"
    >
      <RouterLink to="/" class="shrink-0 rounded-control"><Wordmark /></RouterLink>
      <span
        v-if="system.data.value"
        class="figures hidden rounded-control border border-border px-2 py-0.5 font-mono text-xs text-muted md:inline"
        >v{{ system.data.value.version }}</span
      >

      <button
        type="button"
        class="ml-auto flex h-10 items-center gap-3 rounded-control border border-border bg-surface px-3 text-[0.9375rem] text-muted transition-colors hover:border-border-strong md:mx-auto md:ml-6 md:w-full md:max-w-md lg:ml-auto"
        @click="palette = true"
      >
        <Search class="size-[1.125rem]" aria-hidden="true" />
        <span class="sr-only md:not-sr-only">Search and commands</span>
        <kbd
          aria-hidden="true"
          class="ml-auto hidden rounded border border-border px-1.5 font-mono text-xs md:inline"
          >{{ mac ? "⌘" : "Ctrl" }} K</kbd
        >
      </button>

      <p class="hidden items-center gap-2 text-sm xl:flex" role="status">
        <span class="size-2 rounded-full bg-success" aria-hidden="true" />
        <span class="text-muted">Running</span>
      </p>
      <RouterLink
        to="/inbox"
        class="hidden h-10 items-center gap-2 rounded-control bg-primary px-4 text-[0.9375rem] font-semibold text-on-primary transition-[filter] duration-150 hover:brightness-110 sm:inline-flex"
      >
        <ScanLine class="size-[1.125rem]" aria-hidden="true" />
        Scan a receipt
      </RouterLink>
      <ThemeToggle />
      <button
        v-if="me.data.value"
        type="button"
        class="inline-flex size-9 shrink-0 items-center justify-center rounded-control text-muted transition-colors hover:bg-raised hover:text-text"
        aria-label="Sign out"
        @click="leave"
      >
        <LogOut class="size-[1.125rem]" aria-hidden="true" />
      </button>
    </header>

    <div class="lg:grid lg:grid-cols-[16rem_1fr] lg:gap-6 lg:px-6 lg:pt-6">
      <aside class="hidden lg:block">
        <div class="sticky top-22 grid gap-4">
          <SpaceSwitcher />
          <nav class="rounded-panel border border-border bg-surface p-2" aria-label="Sections">
            <ul class="grid gap-0.5">
              <li v-for="entry in NAVIGATION" :key="entry.name">
                <RouterLink
                  :to="entry.path"
                  class="flex items-center gap-3 rounded-control px-3 py-2.5 text-[0.9375rem] text-muted transition-colors hover:bg-raised hover:text-text aria-[current=page]:bg-raised aria-[current=page]:font-semibold aria-[current=page]:text-text"
                  :class="{ 'bg-raised font-semibold text-text': within(entry.path) }"
                >
                  <component :is="entry.icon" class="size-[1.125rem] shrink-0" aria-hidden="true" />
                  {{ entry.label }}
                </RouterLink>
              </li>
            </ul>
          </nav>
          <div v-if="me.data.value" class="px-3 text-sm">
            <p class="truncate font-semibold">{{ me.data.value.displayName }}</p>
            <p class="truncate text-muted">{{ me.data.value.email }}</p>
          </div>
        </div>
      </aside>

      <div class="px-4 pt-3 lg:hidden"><SpaceSwitcher /></div>

      <main id="main" class="min-w-0 px-4 pb-28 pt-6 sm:px-6 lg:px-0 lg:pb-12 lg:pt-0">
        <RouterView />
      </main>
    </div>

    <nav
      class="fixed inset-x-0 bottom-0 z-40 border-t border-border bg-bg/95 pb-[env(safe-area-inset-bottom)] backdrop-blur lg:hidden"
      aria-label="Sections"
    >
      <ul class="grid grid-cols-4">
        <li v-for="entry in primary" :key="entry.name">
          <RouterLink
            :to="entry.path"
            class="flex flex-col items-center gap-1 py-2.5 text-[0.75rem] text-muted aria-[current=page]:font-semibold aria-[current=page]:text-primary"
          >
            <component :is="entry.icon" class="size-5" aria-hidden="true" />
            {{ entry.label }}
          </RouterLink>
        </li>
      </ul>
    </nav>

    <CommandPalette v-model:open="palette" @sign-out="leave" />
  </div>
</template>
