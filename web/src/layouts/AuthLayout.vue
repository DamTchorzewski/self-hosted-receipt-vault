<script setup lang="ts">
import { RouterView } from "vue-router";
import ThemeToggle from "@/components/ThemeToggle.vue";
import Wordmark from "@/components/Wordmark.vue";
</script>

<template>
  <div class="grid-texture flex min-h-dvh flex-col px-4 py-5 sm:px-8">
    <header class="flex items-center justify-between">
      <Wordmark />
      <ThemeToggle />
    </header>
    <main id="main" class="flex flex-1 items-start justify-center pb-10 pt-[min(10vh,5rem)]">
      <RouterView />
    </main>
  </div>
</template>
