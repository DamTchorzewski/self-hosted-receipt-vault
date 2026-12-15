<script setup lang="ts">
/**
 * High / Check / Low with an icon, and why on hover or focus (DESIGN.md: confidence is per field, with its reason).
 */
import { CircleAlert, CircleCheck, TriangleAlert } from "lucide-vue-next";
import {
  TooltipContent,
  TooltipPortal,
  TooltipProvider,
  TooltipRoot,
  TooltipTrigger,
} from "reka-ui";
import { computed } from "vue";
import type { Confidence, FindingSource } from "@/api/extraction";
import { CONFIDENCE_LABELS, SOURCE_LABELS } from "@/lib/extraction";

const props = defineProps<{
  confidence: Confidence;
  reason: string;
  source?: FindingSource;
}>();

const look = computed(
  () =>
    ({
      HIGH: { icon: CircleCheck, tone: "border-success/50 text-success" },
      CHECK: { icon: TriangleAlert, tone: "border-warning/60 text-warning" },
      LOW: { icon: CircleAlert, tone: "border-danger/60 text-danger" },
    })[props.confidence],
);
</script>

<template>
  <TooltipProvider :delay-duration="150">
    <TooltipRoot>
      <TooltipTrigger
        type="button"
        class="inline-flex min-h-7 shrink-0 items-center gap-1 rounded-full border px-2 text-xs font-semibold"
        :class="look.tone"
        :aria-label="`${CONFIDENCE_LABELS[props.confidence]} confidence: ${props.reason}`"
      >
        <component :is="look.icon" class="size-3.5" aria-hidden="true" />
        {{ CONFIDENCE_LABELS[props.confidence] }}
      </TooltipTrigger>
      <TooltipPortal>
        <TooltipContent
          side="top"
          :side-offset="6"
          class="z-50 max-w-72 rounded-control border border-border-strong bg-raised px-3 py-2 text-sm text-text shadow-sm"
        >
          <p>{{ props.reason }}</p>
          <p v-if="props.source" class="mt-1 text-xs text-muted">
            {{ SOURCE_LABELS[props.source] }}
          </p>
        </TooltipContent>
      </TooltipPortal>
    </TooltipRoot>
  </TooltipProvider>
</template>
