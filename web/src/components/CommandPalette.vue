<script setup lang="ts">
/**
 * ⌘K / Ctrl+K: jump to a section, switch the space, change the theme, sign out. Searching documents and items
 * joins it with the search module (M6).
 */
import { Building2, LogOut, Moon, Search, Sun } from "lucide-vue-next";
import {
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from "reka-ui";
import { computed, onBeforeUnmount, onMounted, ref, watch, type Component } from "vue";
import { useRouter } from "vue-router";
import { useMe } from "@/api/account";
import { NAVIGATION } from "@/lib/navigation";
import { selectSpace } from "@/lib/space";
import { theme, toggleTheme } from "@/lib/theme";

const open = defineModel<boolean>("open", { default: false });
const emit = defineEmits<{ signOut: [] }>();

const router = useRouter();
const me = useMe();
const query = ref("");
const active = ref(0);

interface Command {
  id: string;
  label: string;
  group: string;
  icon: Component;
  run: () => void;
}

const commands = computed<Command[]>(() => [
  ...NAVIGATION.filter((entry) => !entry.admin || me.data.value?.instanceAdmin).map((entry) => ({
    id: `go-${entry.name}`,
    label: entry.label,
    group: "Go to",
    icon: entry.icon,
    run: () => void router.push(entry.path),
  })),
  ...(me.data.value?.spaces ?? []).map((space) => ({
    id: `space-${space.id}`,
    label: space.name,
    group: "Switch space",
    icon: Building2,
    run: () => selectSpace(space.id),
  })),
  {
    id: "theme",
    label: theme.value === "dark" ? "Use the light theme" : "Use the dark theme",
    group: "Preferences",
    icon: theme.value === "dark" ? Sun : Moon,
    run: toggleTheme,
  },
  { id: "sign-out", label: "Sign out", group: "Account", icon: LogOut, run: () => emit("signOut") },
]);

const results = computed(() => {
  const words = query.value.toLowerCase().split(/\s+/).filter(Boolean);
  return commands.value.filter((command) =>
    words.every((word) => `${command.label} ${command.group}`.toLowerCase().includes(word)),
  );
});

watch(query, () => (active.value = 0));
watch(open, (value) => {
  if (value) {
    query.value = "";
    active.value = 0;
  }
});

function run(command: Command | undefined) {
  if (!command) return;
  open.value = false;
  command.run();
}

function onKey(event: KeyboardEvent) {
  if (event.key === "ArrowDown") {
    event.preventDefault();
    active.value = Math.min(active.value + 1, results.value.length - 1);
  } else if (event.key === "ArrowUp") {
    event.preventDefault();
    active.value = Math.max(active.value - 1, 0);
  } else if (event.key === "Enter") {
    event.preventDefault();
    run(results.value[active.value]);
  }
}

function shortcut(event: KeyboardEvent) {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") {
    event.preventDefault();
    open.value = !open.value;
  }
}
onMounted(() => window.addEventListener("keydown", shortcut));
onBeforeUnmount(() => window.removeEventListener("keydown", shortcut));
</script>

<template>
  <DialogRoot v-model:open="open">
    <DialogPortal>
      <DialogOverlay class="fixed inset-0 z-50 bg-black/55" />
      <DialogContent
        class="fixed left-1/2 top-[12vh] z-50 w-[min(36rem,calc(100vw-2rem))] -translate-x-1/2 overflow-hidden rounded-panel border border-border bg-surface text-text"
        @keydown="onKey"
      >
        <DialogTitle class="sr-only">Command palette</DialogTitle>
        <DialogDescription class="sr-only">
          Type to filter, use the arrow keys to choose and Enter to run.
        </DialogDescription>
        <div class="flex items-center gap-3 border-b border-border px-4">
          <Search class="size-[1.125rem] text-muted" aria-hidden="true" />
          <input
            v-model="query"
            role="combobox"
            aria-expanded="true"
            aria-controls="command-results"
            :aria-activedescendant="results[active] ? `command-${results[active]?.id}` : undefined"
            aria-label="Command"
            placeholder="Go to a section, switch the space…"
            class="min-h-13 flex-1 bg-transparent text-[0.9375rem] outline-none placeholder:text-muted"
          />
        </div>
        <ul
          id="command-results"
          role="listbox"
          aria-label="Commands"
          class="max-h-[50vh] overflow-y-auto p-2"
        >
          <li
            v-for="(command, index) in results"
            :id="`command-${command.id}`"
            :key="command.id"
            role="option"
            :aria-selected="index === active"
            class="flex cursor-pointer items-center gap-3 rounded-control px-3 py-2.5 text-[0.9375rem] aria-selected:bg-raised"
            @mouseenter="active = index"
            @click="run(command)"
          >
            <component :is="command.icon" class="size-[1.125rem] text-muted" aria-hidden="true" />
            <span class="flex-1">{{ command.label }}</span>
            <span class="text-sm text-muted">{{ command.group }}</span>
          </li>
          <li v-if="!results.length" class="px-3 py-6 text-center text-sm text-muted">
            Nothing matches “{{ query }}”.
          </li>
        </ul>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
