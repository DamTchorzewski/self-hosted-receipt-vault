<script setup lang="ts">
/**
 * What was spent in each of the last twelve months, as small bars (DESIGN.md: tables with sparklines). A month with
 * nothing spent keeps a hairline so the twelve slots stay readable; the label says the same in words.
 */
import VChart from "vue-echarts";
import { computed } from "vue";
import { SVG, useChartColors } from "@/lib/charts";

const props = defineProps<{ values: number[]; label: string }>();

const colors = useChartColors();
const option = computed(() => {
  const highest = Math.max(...props.values, 0);
  const hairline = highest * 0.03;
  return {
    animation: false,
    grid: { left: 0, right: 0, top: 2, bottom: 0 },
    xAxis: { type: "category", show: false, data: props.values.map((_, i) => i) },
    yAxis: { type: "value", show: false, min: 0, max: highest || 1 },
    series: [
      {
        type: "bar",
        silent: true,
        barCategoryGap: "25%",
        data: props.values.map((v) => ({
          value: v > 0 ? v : hairline,
          itemStyle: { color: v > 0 ? colors.value.steel : colors.value.border, borderRadius: 1 },
        })),
      },
    ],
  };
});
</script>

<template>
  <div role="img" :aria-label="label" class="h-6 w-24">
    <VChart :option="option" :init-options="SVG" autoresize aria-hidden="true" />
  </div>
</template>
