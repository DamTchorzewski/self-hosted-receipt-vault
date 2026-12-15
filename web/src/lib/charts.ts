/**
 * ECharts for the cost and value charts (DESIGN.md): only the parts used, drawn as SVG, coloured from the design
 * tokens of the current theme. Colours are read from CSS and turned into rgb() so ECharts can lighten and fade them.
 */
import { BarChart, LineChart } from "echarts/charts";
import { GridComponent, MarkLineComponent, TooltipComponent } from "echarts/components";
import { use } from "echarts/core";
import { SVGRenderer } from "echarts/renderers";
import { computed, nextTick, ref, watch } from "vue";
import { theme } from "./theme";

use([BarChart, LineChart, GridComponent, TooltipComponent, MarkLineComponent, SVGRenderer]);

export interface ChartColors {
  text: string;
  muted: string;
  border: string;
  surface: string;
  primary: string;
  steel: string;
  series: string[];
}

let probe: CanvasRenderingContext2D | null = null;

/** Any CSS colour (oklch included) as rgb()/rgba(), by painting one pixel. */
export function toRgb(color: string): string {
  probe ??= document.createElement("canvas").getContext("2d", { willReadFrequently: true });
  if (!probe || !color) return color;
  probe.clearRect(0, 0, 1, 1);
  probe.fillStyle = "#000";
  probe.fillStyle = color;
  probe.fillRect(0, 0, 1, 1);
  const [r, g, b, a] = probe.getImageData(0, 0, 1, 1).data;
  return a === 255
    ? `rgb(${r}, ${g}, ${b})`
    : `rgba(${r}, ${g}, ${b}, ${((a ?? 0) / 255).toFixed(3)})`;
}

function read(): ChartColors {
  const style = getComputedStyle(document.documentElement);
  const token = (name: string) => toRgb(style.getPropertyValue(`--color-${name}`).trim());
  return {
    text: token("text"),
    muted: token("muted"),
    border: token("border"),
    surface: token("raised"),
    primary: token("primary"),
    steel: token("steel"),
    series: [1, 2, 3, 4, 5].map((n) => token(`series-${n}`)),
  };
}

const colors = ref<ChartColors | null>(null);
watch(
  theme,
  async () => {
    await nextTick();
    colors.value = read();
  },
  { immediate: true },
);

/** The chart colours of the theme in use; they change when the theme does. */
export function useChartColors() {
  return computed(() => colors.value ?? read());
}

/** The tooltip box in the app's look. */
export function tooltipStyle(c: ChartColors) {
  return {
    backgroundColor: c.surface,
    borderColor: c.border,
    borderWidth: 1,
    padding: [8, 12],
    textStyle: { color: c.text, fontFamily: "Manrope, sans-serif", fontSize: 13 },
    extraCssText: "border-radius: 8px; box-shadow: none;",
  };
}

/** Every chart is drawn as SVG: crisp at any zoom, and the only renderer registered above. */
export const SVG = { renderer: "svg" } as const;
