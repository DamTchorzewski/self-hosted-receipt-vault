<script setup lang="ts">
/** Which space the app shows; one space needs no switch, only its name. */
import { Building2 } from "lucide-vue-next";
import { useId } from "vue";
import { useMe } from "@/api/account";
import { selectSpace, useCurrentSpace } from "@/lib/space";

const me = useMe();
const current = useCurrentSpace(() => me.data.value);
const id = useId();
</script>

<template>
  <div v-if="me.data.value && me.data.value.spaces.length > 1" class="grid gap-1.5">
    <label :for="id" class="px-0.5 text-sm font-semibold text-muted">Space</label>
    <div class="relative">
      <Building2
        class="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-primary"
        aria-hidden="true"
      />
      <select
        :id="id"
        :value="current?.id"
        class="h-10 w-full rounded-control border border-border-strong bg-surface pl-9 pr-2 text-[0.9375rem] font-semibold"
        @change="selectSpace(($event.target as HTMLSelectElement).value)"
      >
        <option v-for="space in me.data.value.spaces" :key="space.id" :value="space.id">
          {{ space.name }}
        </option>
      </select>
    </div>
  </div>
  <p
    v-else-if="current"
    class="flex items-center gap-2 truncate rounded-control border border-border bg-surface px-3 py-2 text-[0.9375rem] font-semibold"
  >
    <Building2 class="size-4 shrink-0 text-primary" aria-hidden="true" />
    {{ current.name }}
  </p>
</template>
