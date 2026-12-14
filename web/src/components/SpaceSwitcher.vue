<script setup lang="ts">
/** Which space the app shows: a folder tab per space; one space needs no switch. */
import { useId } from "vue";
import { useMe } from "@/api/account";
import { selectSpace, useCurrentSpace } from "@/lib/space";

const me = useMe();
const current = useCurrentSpace(() => me.data.value);
const id = useId();
</script>

<template>
  <div v-if="me.data.value && me.data.value.spaces.length > 1" class="grid gap-1.5">
    <label :for="id" class="px-0.5 text-xs font-semibold uppercase tracking-widest text-ink-soft"
      >Space</label
    >
    <select
      :id="id"
      :value="current?.id"
      class="min-h-9 w-full rounded-control border border-board-edge bg-manila-wash px-2 text-sm font-semibold text-manila-ink"
      @change="selectSpace(($event.target as HTMLSelectElement).value)"
    >
      <option v-for="space in me.data.value.spaces" :key="space.id" :value="space.id">
        {{ space.name }}
      </option>
    </select>
  </div>
  <p
    v-else-if="current"
    class="truncate rounded-control bg-manila-wash px-2 py-1.5 text-sm font-semibold text-manila-ink"
  >
    {{ current.name }}
  </p>
</template>
