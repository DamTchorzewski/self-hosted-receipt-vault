import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { computed, type Ref } from "vue";
import { ApiProblem, api, toProblem, unwrap, type Schemas } from "./client";

export type ExtractionView = Schemas["ExtractionView"];
export type Fields = Schemas["Fields"];
export type Finding = Schemas["Finding"];
export type Confidence = Finding["confidence"];
export type FindingSource = Finding["source"];
export type ExtractedLine = Schemas["Line"];
export type ReviewItem = Schemas["ReviewItem"];
export type ConfirmationInput = Schemas["ConfirmationInput"];

/** While the details are being read, the page asks again this often. */
const READING_POLL_MS = 2000;

const key = (spaceId: string | undefined) => ["spaces", spaceId, "extraction"] as const;

/**
 * The details read from one document. A 404 means "not read yet"; while `poll` is true (the document is being read,
 * or the details are being read again; told the details it has now), the page keeps asking.
 */
export function useExtraction(
  spaceId: Ref<string | undefined>,
  documentId: Ref<string>,
  poll: (current: ExtractionView | undefined) => boolean,
) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), documentId.value]),
    enabled: () => spaceId.value !== undefined,
    retry: (count, error) => !(error instanceof ApiProblem && error.status === 404) && count < 2,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/documents/{documentId}/extraction", {
          params: { path: { spaceId: spaceId.value ?? "", documentId: documentId.value } },
        }),
      ),
    refetchInterval: (query) => (poll(query.state.data) ? READING_POLL_MS : false),
  });
}

export function useConfirmExtraction(spaceId: Ref<string | undefined>, documentId: Ref<string>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (body: ConfirmationInput) =>
      unwrap(
        await api.PUT("/api/spaces/{spaceId}/documents/{documentId}/extraction", {
          params: { path: { spaceId: spaceId.value ?? "", documentId: documentId.value } },
          body,
        }),
      ),
    onSuccess: (view) => {
      client.setQueryData([...key(spaceId.value), documentId.value], view);
      void client.invalidateQueries({ queryKey: [...key(spaceId.value), "to-review"] });
    },
  });
}

export function useReadExtractionAgain(spaceId: Ref<string | undefined>, documentId: Ref<string>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      const { error, response } = await api.POST(
        "/api/spaces/{spaceId}/documents/{documentId}/extraction/read",
        { params: { path: { spaceId: spaceId.value ?? "", documentId: documentId.value } } },
      );
      if (error !== undefined || !response.ok) throw toProblem(response, error);
    },
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: [...key(spaceId.value), "to-review"] });
    },
  });
}

/** Documents whose details wait for a member, newest first. */
export function useToReview(spaceId: Ref<string | undefined>, size = 8) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "to-review", size]),
    enabled: () => spaceId.value !== undefined,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/extractions/to-review", {
          params: { path: { spaceId: spaceId.value ?? "" }, query: { size } },
        }),
      ),
    refetchInterval: 10_000,
  });
}
