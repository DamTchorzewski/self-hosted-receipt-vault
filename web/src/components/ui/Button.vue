<script setup lang="ts">
/** The one button. `primary` is bronze, `secondary` an outlined control, `quiet` reads as a link, `danger` red. */
import { cn } from "@/lib/utils";

const props = withDefaults(
  defineProps<{
    variant?: "primary" | "secondary" | "quiet" | "danger";
    type?: "button" | "submit";
    busy?: boolean;
    disabled?: boolean;
    class?: string;
  }>(),
  { variant: "primary", type: "button", busy: false, disabled: false, class: "" },
);

const variants = {
  primary: "bg-primary text-on-primary hover:brightness-110",
  secondary: "border border-border-strong bg-surface text-text hover:bg-raised",
  quiet: "px-2 text-primary underline-offset-4 hover:underline",
  danger: "border border-danger bg-surface text-danger hover:bg-danger-wash",
};
</script>

<template>
  <button
    :type="props.type"
    :disabled="props.disabled || props.busy"
    :aria-busy="props.busy || undefined"
    :class="
      cn(
        'inline-flex min-h-10 items-center justify-center gap-2 rounded-control px-4 text-[0.9375rem] font-semibold transition-[background-color,filter] duration-150 disabled:cursor-not-allowed disabled:opacity-60',
        variants[props.variant],
        props.class,
      )
    "
  >
    <slot />
  </button>
</template>
