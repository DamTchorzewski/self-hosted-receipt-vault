import { useQuery } from "@tanstack/vue-query";
import { computed, type Ref } from "vue";
import { api, unwrap, type Schemas } from "./client";

export type MeaningResults = Schemas["Results"];
export type MeaningHit = Schemas["Hit"];

/** Documents of the space by what they are about; time words ("last spring") become a range. */
export function useSearchByMeaning(spaceId: Ref<string | undefined>, query: Ref<string>) {
  return useQuery({
    queryKey: computed(() => ["spaces", spaceId.value, "search", "meaning", query.value]),
    enabled: computed(() => Boolean(spaceId.value) && query.value.trim().length > 0),
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/search/semantic", {
          params: { path: { spaceId: spaceId.value as string }, query: { q: query.value } },
        }),
      ),
  });
}
