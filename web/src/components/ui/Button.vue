<script setup lang="ts">
/** The one button. `primary` is carbon ink, `quiet` reads as text, `danger` is the rubber stamp. */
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
  primary: "bg-carbon text-paper hover:bg-carbon-bright dark:text-board",
  secondary: "bg-paper text-ink shadow-[inset_0_0_0_1px_var(--color-board-edge)] hover:bg-board/60",
  quiet: "px-2 text-carbon underline-offset-4 hover:underline",
  danger: "bg-paper text-stamp shadow-[inset_0_0_0_1px_var(--color-stamp)] hover:bg-stamp-wash",
};
</script>

<template>
  <button
    :type="props.type"
    :disabled="props.disabled || props.busy"
    :aria-busy="props.busy || undefined"
    :class="
      cn(
        'inline-flex min-h-10 items-center justify-center gap-2 rounded-control px-4 text-[0.9375rem] font-semibold transition-colors disabled:cursor-not-allowed disabled:opacity-60',
        variants[props.variant],
        props.class,
      )
    "
  >
    <slot />
  </button>
</template>
