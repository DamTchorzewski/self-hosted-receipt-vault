import { computed, onBeforeUnmount, ref, watch } from "vue";
import { useRoute, useRouter, type LocationQueryValue } from "vue-router";
import type { DocumentFilter, DocumentKind } from "@/api/documents";
import { KIND_LABELS } from "@/lib/documents";

const one = (value: LocationQueryValue | LocationQueryValue[] | undefined): string | undefined => {
  const first = Array.isArray(value) ? value[0] : value;
  return first ?? undefined;
};

/**
 * The search and filters of a documents page, kept in the address (`?q=&tag=&kind=`), so a search can be bookmarked
 * and Back returns to it. Typing is sent 300 ms after the last key.
 */
export function useDocumentQuery() {
  const route = useRoute();
  const router = useRouter();
  const typed = ref(one(route.query.q) ?? "");
  let timer: ReturnType<typeof setTimeout> | undefined;

  const filter = computed<DocumentFilter>(() => {
    const kind = one(route.query.kind);
    return {
      q: one(route.query.q)?.trim() || undefined,
      tag: one(route.query.tag) || undefined,
      kind: kind && kind in KIND_LABELS ? (kind as DocumentKind) : undefined,
    };
  });

  function set(change: Partial<Record<"q" | "tag" | "kind", string | undefined>>): void {
    const query: Record<string, LocationQueryValue | LocationQueryValue[] | undefined> = {
      ...route.query,
      ...change,
    };
    for (const [key, value] of Object.entries(query)) {
      if (value === undefined || value === "") delete query[key];
    }
    void router.replace({ query });
  }

  watch(typed, (value) => {
    clearTimeout(timer);
    timer = setTimeout(() => set({ q: value.trim() || undefined }), 300);
  });
  watch(
    () => route.query.q,
    (q) => {
      if ((one(q) ?? "") !== typed.value.trim()) typed.value = one(q) ?? "";
    },
  );
  onBeforeUnmount(() => clearTimeout(timer));

  return { typed, filter, set };
}
