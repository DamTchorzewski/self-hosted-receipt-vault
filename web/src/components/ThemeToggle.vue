<script setup lang="ts">
import { Moon, Sun } from "lucide-vue-next";
import { theme, toggleTheme } from "@/lib/theme";
</script>

<template>
  <button
    type="button"
    class="inline-flex size-9 items-center justify-center rounded-control text-ink-soft transition-colors hover:bg-board-edge/60 hover:text-ink"
    :aria-label="theme === 'dark' ? 'Use the light theme' : 'Use the dark theme'"
    @click="toggleTheme"
  >
    <Sun v-if="theme === 'dark'" class="size-[1.125rem]" aria-hidden="true" />
    <Moon v-else class="size-[1.125rem]" aria-hidden="true" />
  </button>
</template>
