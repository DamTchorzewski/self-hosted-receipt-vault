<script setup lang="ts">
/** A labelled input written on a line, like a field on a form. */
import { useId } from "vue";

const model = defineModel<string>({ required: true });
const props = withDefaults(
  defineProps<{
    label: string;
    type?: string;
    autocomplete?: string;
    hint?: string;
    required?: boolean;
    minlength?: number;
    maxlength?: number;
  }>(),
  {
    type: "text",
    autocomplete: "off",
    hint: undefined,
    required: true,
    minlength: undefined,
    maxlength: 200,
  },
);
const id = useId();
</script>

<template>
  <div class="grid gap-1.5">
    <label :for="id" class="text-sm font-semibold text-ink">{{ props.label }}</label>
    <input
      :id="id"
      v-model="model"
      :type="props.type"
      :autocomplete="props.autocomplete"
      :required="props.required"
      :minlength="props.minlength"
      :maxlength="props.maxlength"
      :aria-describedby="props.hint ? `${id}-hint` : undefined"
      class="min-h-11 w-full rounded-control border border-board-edge bg-paper px-3 text-[0.9375rem] text-ink placeholder:text-ink-faint focus-visible:border-carbon-bright"
    />
    <p v-if="props.hint" :id="`${id}-hint`" class="text-sm text-ink-soft">{{ props.hint }}</p>
  </div>
</template>
