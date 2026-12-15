<script setup lang="ts">
/** Tags as removable chips and a field to add more (Enter or comma); known tags are offered as you type. */
import { X } from "lucide-vue-next";
import { ref, useId } from "vue";

const model = defineModel<string[]>({ required: true });
defineProps<{ suggestions: string[] }>();
const draft = ref("");
const id = useId();
const MAX_TAG = 40;
const MAX_TAGS = 20;

function commit(): void {
  const value = draft.value.trim().replace(/\s+/g, " ").toLowerCase().slice(0, MAX_TAG);
  draft.value = "";
  if (value && !model.value.includes(value) && model.value.length < MAX_TAGS) {
    model.value = [...model.value, value];
  }
}

function remove(tag: string): void {
  model.value = model.value.filter((t) => t !== tag);
}

function key(event: KeyboardEvent): void {
  if (event.key === "Enter" || event.key === ",") {
    event.preventDefault();
    commit();
  } else if (event.key === "Backspace" && !draft.value && model.value.length) {
    model.value = model.value.slice(0, -1);
  }
}
</script>

<template>
  <div class="grid gap-1.5">
    <label :for="id" class="text-sm font-semibold text-text">Tags</label>
    <div
      class="flex min-h-11 flex-wrap items-center gap-1.5 rounded-control border border-border-strong bg-surface px-2 py-1.5 focus-within:border-primary"
    >
      <span
        v-for="tag in model"
        :key="tag"
        class="inline-flex items-center gap-1 rounded-full border border-border bg-raised py-0.5 pl-2.5 pr-1 text-sm"
      >
        {{ tag }}
        <button
          type="button"
          class="grid size-5 place-items-center rounded-full text-muted hover:bg-border hover:text-text"
          @click="remove(tag)"
        >
          <X class="size-3.5" aria-hidden="true" />
          <span class="sr-only">Remove the tag {{ tag }}</span>
        </button>
      </span>
      <input
        :id="id"
        v-model="draft"
        :list="`${id}-known`"
        :maxlength="MAX_TAG"
        :aria-describedby="`${id}-hint`"
        class="min-h-8 min-w-32 flex-1 bg-transparent px-1 text-[0.9375rem] outline-none placeholder:text-muted"
        placeholder="Add a tag"
        @keydown="key"
        @blur="commit"
      />
      <datalist :id="`${id}-known`">
        <option v-for="tag in suggestions" :key="tag" :value="tag" />
      </datalist>
    </div>
    <p :id="`${id}-hint`" class="text-sm text-muted">Press Enter after each tag.</p>
  </div>
</template>
