import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";
import { ENTRY_ROUTES, ROUTES, mockApi } from "./helpers";

for (const scheme of ["light", "dark"] as const) {
  for (const route of [...ROUTES, ...ENTRY_ROUTES]) {
    test(`${route.path} meets WCAG 2.2 AA (${scheme})`, async ({ page }) => {
      await mockApi(page, {
        signedIn: !route.path.startsWith("/sign") && !route.path.startsWith("/invite"),
      });
      await page.emulateMedia({ colorScheme: scheme, reducedMotion: "reduce" });
      await page.goto(route.path);
      await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
      const results = await new AxeBuilder({ page })
        .withTags(["wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa"])
        .analyze();
      expect(
        results.violations.map(
          (v) => `${v.id}: ${v.nodes.map((n) => n.target.join(" ")).join(", ")}`,
        ),
      ).toEqual([]);
    });
  }
}
