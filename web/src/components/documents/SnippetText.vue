<script setup lang="ts">
/** A search snippet with the matched words marked; built from text parts, never from HTML. */
import { computed } from "vue";
import { snippetParts } from "@/lib/documents";

const props = defineProps<{ snippet?: string }>();
const parts = computed(() => snippetParts(props.snippet));
</script>

<template>
  <p v-if="parts.length" class="text-sm leading-relaxed text-muted">
    <template v-for="(part, index) in parts" :key="index">
      <mark v-if="part.match" class="rounded-sm bg-primary-wash px-0.5 font-semibold text-text">{{
        part.text
      }}</mark>
      <template v-else>{{ part.text }}</template>
    </template>
  </p>
</template>
