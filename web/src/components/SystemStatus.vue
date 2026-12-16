<script setup lang="ts">
/** The optional parts of the instance in the header: OCR and the local AI, on, off or with a problem, and why. */
import {
  TooltipContent,
  TooltipPortal,
  TooltipProvider,
  TooltipRoot,
  TooltipTrigger,
} from "reka-ui";
import { computed } from "vue";
import { useSystemInfo } from "@/api/system";

const system = useSystemInfo();
const capabilities = computed(() => system.data.value?.capabilities ?? []);

const DOT = { ON: "bg-success", OFF: "bg-muted/60", PROBLEM: "bg-warning" } as const;
const STATE = { ON: "on", OFF: "off", PROBLEM: "needs attention" } as const;
</script>

<template>
  <TooltipProvider :delay-duration="150">
    <ul class="hidden items-center gap-1.5 xl:flex" aria-label="System status">
      <li v-for="capability in capabilities" :key="capability.id">
        <TooltipRoot>
          <TooltipTrigger
            type="button"
            class="inline-flex h-8 items-center gap-2 rounded-full border border-border px-2.5 text-sm text-muted transition-colors hover:border-border-strong hover:text-text"
            :aria-label="`${capability.label}: ${STATE[capability.state]}. ${capability.detail}`"
          >
            <span class="size-2 rounded-full" :class="DOT[capability.state]" aria-hidden="true" />
            {{ capability.label }}
          </TooltipTrigger>
          <TooltipPortal>
            <TooltipContent
              side="bottom"
              :side-offset="6"
              class="z-50 max-w-72 rounded-control border border-border-strong bg-raised px-3 py-2 text-sm text-text shadow-sm"
            >
              {{ capability.detail }}
            </TooltipContent>
          </TooltipPortal>
        </TooltipRoot>
      </li>
    </ul>
  </TooltipProvider>
</template>
