<script setup lang="ts">
/**
 * A small "i" that opens a longer explanation on click, tap or Enter, so a compact card keeps one short line and the
 * detail is still there. A popover rather than a hover tooltip, so it works on a touch screen too.
 */
import { Info } from "lucide-vue-next";
import { PopoverContent, PopoverPortal, PopoverRoot, PopoverTrigger } from "reka-ui";

defineProps<{
  /** What the explanation is about, for the button's name: "About Value of your items". */
  about: string;
  text: string;
}>();
</script>

<template>
  <PopoverRoot>
    <PopoverTrigger
      type="button"
      class="-m-1 inline-grid size-6 shrink-0 place-items-center rounded-full text-muted hover:text-text"
      :aria-label="`About ${about}`"
    >
      <Info class="size-3.5" aria-hidden="true" />
    </PopoverTrigger>
    <PopoverPortal>
      <PopoverContent
        side="bottom"
        align="start"
        :side-offset="6"
        class="z-50 max-w-72 rounded-control border border-border-strong bg-raised px-3 py-2 text-sm text-text shadow-sm"
      >
        {{ text }}
      </PopoverContent>
    </PopoverPortal>
  </PopoverRoot>
</template>
