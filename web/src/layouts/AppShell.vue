<script setup lang="ts">
/**
 * The frame of every signed-in page. On a desktop, as in the concept: a header with the name and build tag, a wide
 * search in the middle, one system status, "Scan receipt" and the avatar menu (space, theme, sign out), and a sidebar
 * of sections with their counts. On a phone it is its own layout, as in the phone concept: a compact header (name, version, one status
 * line, search, the avatar that opens the account sheet), the tab bar Overview / Items / Documents / Warranties, and
 * a floating "Scan receipt" button that opens the camera and sends the photo to the inbox to be read.
 */
import { Plus, ScanLine, Search } from "lucide-vue-next";
import { computed, ref } from "vue";
import { RouterLink, RouterView, useRoute, useRouter } from "vue-router";
import AccountMenu from "@/components/AccountMenu.vue";
import AccountSheet from "@/components/AccountSheet.vue";
import CommandPalette from "@/components/CommandPalette.vue";
import SystemStatus from "@/components/SystemStatus.vue";
import Wordmark from "@/components/Wordmark.vue";
import { useMe, useSignOut } from "@/api/account";
import { useDocuments } from "@/api/documents";
import { useItems } from "@/api/items";
import { useSystemInfo } from "@/api/system";
import { useCoverageSummary } from "@/api/warranties";
import { pendingPhotos, statusLine } from "@/lib/capture";
import { NAVIGATION, TABS } from "@/lib/navigation";
import { useCurrentSpace } from "@/lib/space";

const system = useSystemInfo();
const me = useMe();
const space = useCurrentSpace(() => me.data.value);
const signOut = useSignOut();
const router = useRouter();
const route = useRoute();
/** A page below a section (a document under Documents) keeps the section marked. */
const within = (path: string) => path !== "/" && route.path.startsWith(`${path}/`);
/** In the tab bar the inbox belongs to Documents. */
const inTab = (path: string) => within(path) || (path === "/documents" && route.path === "/inbox");
const palette = ref(false);
const account = ref(false);
const mac = computed(() => /Mac|iPhone|iPad/.test(navigator.userAgent));
const sections = computed(() =>
  NAVIGATION.filter(
    (entry) => entry.sidebar !== false && (!entry.admin || me.data.value?.instanceAdmin),
  ),
);
/** The counts beside the sections, as in the concept's "Asset Registry (32)", from the same queries as the pages. */
const spaceId = computed(() => space.value?.id);
const itemList = useItems(spaceId, ref({}));
const documentList = useDocuments(spaceId, ref({}), 4);
const coverage = useCoverageSummary(spaceId);
const counts = computed<Record<string, number | undefined>>(() => ({
  items: itemList.data.value?.total,
  documents: documentList.data.value?.pages[0]?.total,
  warranties: coverage.data.value?.active,
}));
const status = computed(() => statusLine(system.data.value?.capabilities ?? []));
const initials = computed(() =>
  (me.data.value?.displayName ?? "")
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => word[0]!.toUpperCase())
    .join(""),
);
/** The floating scan button: on the lists, for members who may add documents. */
const scanHere = computed(
  () =>
    space.value !== undefined &&
    space.value.role !== "VIEWER" &&
    ["overview", "items", "documents", "warranties"].includes(String(route.name)),
);
const camera = ref<HTMLInputElement>();

async function photographed(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement;
  const files = Array.from(input.files ?? []);
  input.value = "";
  if (!files.length) return;
  pendingPhotos.value = [...pendingPhotos.value, ...files];
  await router.push("/inbox");
}

async function leave() {
  account.value = false;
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

    <!-- Desktop header -->
    <header
      class="sticky top-0 z-40 hidden h-18 items-center gap-4 border-b border-border bg-bg/90 px-6 backdrop-blur lg:flex"
    >
      <div class="flex min-w-0 flex-1 basis-0 items-center gap-3">
        <RouterLink to="/" class="shrink-0 rounded-control"><Wordmark /></RouterLink>
        <span
          v-if="system.data.value"
          class="figures hidden shrink-0 rounded-control border border-border-strong px-2 py-0.5 font-mono text-xs text-muted xl:inline"
          data-testid="build-tag"
          >[Self-Hosted v{{ system.data.value.version
          }}<template v-if="system.data.value.container"> • Docker</template>]</span
        >
      </div>

      <button
        type="button"
        class="flex h-11 w-full max-w-xl min-w-0 items-center gap-3 rounded-control border border-border bg-surface px-3.5 text-[0.9375rem] text-muted transition-colors hover:border-border-strong"
        @click="palette = true"
      >
        <Search class="size-[1.125rem] shrink-0" aria-hidden="true" />
        <span class="truncate"
          >Search items, receipts, warranties… ({{ mac ? "⌘" : "Ctrl" }} K)</span
        >
        <kbd
          aria-hidden="true"
          class="ml-auto hidden rounded border border-border px-1.5 font-mono text-xs 2xl:inline"
          >{{ mac ? "⌘" : "Ctrl" }} K</kbd
        >
      </button>

      <div class="flex min-w-0 flex-1 basis-0 items-center justify-end gap-3 whitespace-nowrap">
        <SystemStatus />
        <RouterLink
          to="/inbox"
          class="inline-flex h-10 shrink-0 items-center gap-2 rounded-control bg-primary px-4 text-[0.9375rem] font-semibold text-on-primary transition-[filter] duration-150 hover:brightness-110"
        >
          <Plus class="size-[1.125rem]" aria-hidden="true" />
          Scan receipt
        </RouterLink>
        <AccountMenu
          v-if="me.data.value"
          :me="me.data.value"
          :initials="initials"
          @sign-out="leave"
        />
      </div>
    </header>

    <!-- Phone header -->
    <header
      class="sticky top-0 z-40 flex items-center gap-3 border-b border-border bg-bg/90 px-4 pb-2.5 pt-[calc(env(safe-area-inset-top)+0.625rem)] backdrop-blur lg:hidden"
      data-testid="phone-header"
    >
      <RouterLink to="/" class="flex min-w-0 flex-1 items-center gap-2.5 rounded-control">
        <img src="/icon.svg" alt="" class="size-9 shrink-0" width="36" height="36" />
        <span class="min-w-0">
          <span class="flex items-center gap-2">
            <span class="text-[1.0625rem] font-extrabold tracking-[-0.02em]">OwnLedger</span>
            <span
              v-if="system.data.value"
              class="figures rounded border border-border px-1.5 font-mono text-[0.6875rem] text-muted"
              >v{{ system.data.value.version }}</span
            >
          </span>
          <span
            v-if="system.data.value"
            class="flex items-center gap-1.5 text-xs"
            :class="{
              'text-success': status.tone === 'ok',
              'text-warning': status.tone === 'warning',
              'text-muted': status.tone === 'muted',
            }"
          >
            <span
              class="size-1.5 shrink-0 rounded-full"
              :class="{
                'bg-success': status.tone === 'ok',
                'bg-warning': status.tone === 'warning',
                'bg-muted': status.tone === 'muted',
              }"
              aria-hidden="true"
            />
            <span class="truncate">{{ status.text }}</span>
          </span>
        </span>
      </RouterLink>
      <button
        type="button"
        class="grid size-10 shrink-0 place-items-center rounded-full text-muted hover:bg-raised hover:text-text"
        aria-label="Search and commands"
        @click="palette = true"
      >
        <Search class="size-5" aria-hidden="true" />
      </button>
      <button
        v-if="me.data.value"
        type="button"
        class="grid size-10 shrink-0 place-items-center rounded-full border border-primary/60 bg-primary-wash text-sm font-bold text-primary"
        aria-haspopup="dialog"
        @click="account = true"
      >
        <span aria-hidden="true">{{ initials || "?" }}</span>
        <span class="sr-only">Account of {{ me.data.value.displayName }}</span>
      </button>
    </header>

    <div class="lg:grid lg:grid-cols-[16rem_1fr] lg:gap-6 lg:px-6 lg:pt-6">
      <aside class="hidden lg:block">
        <nav
          class="sticky top-24 rounded-panel border border-border bg-surface p-2"
          aria-label="Sections"
        >
          <ul class="grid gap-0.5">
            <li v-for="entry in sections" :key="entry.name">
              <RouterLink
                :to="entry.path"
                class="flex items-center gap-3 rounded-control px-3 py-2.5 text-[0.9375rem] text-muted transition-colors hover:bg-raised hover:text-text aria-[current=page]:bg-raised aria-[current=page]:font-semibold aria-[current=page]:text-text"
                :class="{ 'bg-raised font-semibold text-text': within(entry.path) }"
              >
                <component :is="entry.icon" class="size-[1.125rem] shrink-0" aria-hidden="true" />
                <span
                  >{{ entry.label
                  }}<template v-if="counts[entry.name] !== undefined">
                    <span class="tabular-nums"> ({{ counts[entry.name] }})</span></template
                  ></span
                >
              </RouterLink>
            </li>
          </ul>
        </nav>
      </aside>

      <main id="main" class="min-w-0 px-4 pb-40 pt-5 sm:px-6 lg:px-0 lg:pb-12 lg:pt-0">
        <RouterView />
      </main>
    </div>

    <!-- Phone: the floating scan button, straight to the camera -->
    <label
      v-if="scanHere"
      class="fixed right-4 z-40 inline-flex h-13 cursor-pointer items-center gap-2 rounded-full bg-scan px-5 text-[0.9375rem] font-semibold text-on-scan shadow-lg shadow-black/40 transition-[filter] duration-150 focus-within:outline-2 focus-within:outline-offset-2 focus-within:outline-scan hover:brightness-105 lg:hidden"
      style="bottom: calc(env(safe-area-inset-bottom) + 5rem)"
      data-testid="scan-button"
    >
      <ScanLine class="size-5" aria-hidden="true" />
      Scan receipt
      <input
        ref="camera"
        type="file"
        accept="image/*"
        capture="environment"
        class="sr-only"
        data-testid="scan-camera-input"
        @change="photographed"
      />
    </label>

    <nav
      class="fixed inset-x-0 bottom-0 z-40 border-t border-border bg-bg/95 pb-[env(safe-area-inset-bottom)] backdrop-blur lg:hidden"
      aria-label="Sections"
    >
      <ul class="grid grid-cols-4">
        <li v-for="entry in TABS" :key="entry.name">
          <RouterLink
            :to="entry.path"
            class="flex min-h-16 flex-col items-center justify-center gap-1 text-[0.75rem] font-medium text-muted aria-[current=page]:font-semibold aria-[current=page]:text-primary"
            :class="{ 'font-semibold text-primary': inTab(entry.path) }"
          >
            <component :is="entry.icon" class="size-6" :stroke-width="1.75" aria-hidden="true" />
            {{ entry.label }}
          </RouterLink>
        </li>
      </ul>
    </nav>

    <AccountSheet
      v-if="me.data.value"
      v-model:open="account"
      :me="me.data.value"
      :version="system.data.value?.version"
      @sign-out="leave"
    />
    <CommandPalette v-model:open="palette" @sign-out="leave" />
  </div>
</template>
