import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { computed, type Ref } from "vue";
import { ApiProblem, api, unwrap, type Schemas } from "./client";

export type Coverage = Schemas["CoverageView"];
export type CoverageInput = Schemas["CoverageInput"];
export type CoverageKind = CoverageInput["kind"];
export type CoverageState = Coverage["state"];
export type CoverageSummary = Schemas["Summary"];

export interface CoverageFilter {
  item?: string;
  kind?: CoverageKind;
  state?: CoverageState;
  /** With `to`: the periods that overlap these days (a calendar month), ISO dates. */
  from?: string;
  to?: string;
}

const key = (spaceId: string | undefined) => ["spaces", spaceId, "coverages"] as const;

function clean(filter: CoverageFilter): CoverageFilter {
  return Object.fromEntries(
    Object.entries(filter).filter(([, value]) => value !== undefined && value !== ""),
  );
}

export function useCoverages(spaceId: Ref<string | undefined>, filter: Ref<CoverageFilter>) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "list", filter.value]),
    enabled: () => spaceId.value !== undefined,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/coverages", {
          params: { path: { spaceId: spaceId.value ?? "" }, query: clean(filter.value) },
        }),
      ),
  });
}

export function useCoverage(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "detail", id.value]),
    enabled: () => spaceId.value !== undefined && id.value !== "",
    retry: (count, error) => !(error instanceof ApiProblem && error.status === 404) && count < 2,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/coverages/{coverageId}", {
          params: { path: { spaceId: spaceId.value ?? "", coverageId: id.value } },
        }),
      ),
  });
}

/** How many are running and ending soon, and the next to end: the overview's figures. */
export function useCoverageSummary(spaceId: Ref<string | undefined>) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "summary"]),
    enabled: () => spaceId.value !== undefined,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/coverages/summary", {
          params: { path: { spaceId: spaceId.value ?? "" } },
        }),
      ),
  });
}

function useCoverageMutation<A, R>(spaceId: Ref<string | undefined>, run: (args: A) => Promise<R>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: run,
    onSuccess: () => client.invalidateQueries({ queryKey: key(spaceId.value) }),
  });
}

export function useSaveCoverage(spaceId: Ref<string | undefined>) {
  return useCoverageMutation(spaceId, async (args: { id?: string; body: CoverageInput }) =>
    args.id
      ? unwrap(
          await api.PUT("/api/spaces/{spaceId}/coverages/{coverageId}", {
            params: { path: { spaceId: spaceId.value ?? "", coverageId: args.id } },
            body: args.body,
          }),
        )
      : unwrap(
          await api.POST("/api/spaces/{spaceId}/coverages", {
            params: { path: { spaceId: spaceId.value ?? "" } },
            body: args.body,
          }),
        ),
  );
}

export function useMarkDone(spaceId: Ref<string | undefined>) {
  return useCoverageMutation(spaceId, async (id: string) =>
    unwrap(
      await api.POST("/api/spaces/{spaceId}/coverages/{coverageId}/done", {
        params: { path: { spaceId: spaceId.value ?? "", coverageId: id } },
      }),
    ),
  );
}

export function useDeleteCoverage(spaceId: Ref<string | undefined>) {
  return useCoverageMutation(spaceId, async (id: string) => {
    unwrap(
      await api.DELETE("/api/spaces/{spaceId}/coverages/{coverageId}", {
        params: { path: { spaceId: spaceId.value ?? "", coverageId: id } },
      }),
    );
  });
}
