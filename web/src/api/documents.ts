import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { computed, reactive, type Ref } from "vue";
import { ApiProblem, api, toProblem, unwrap, type Schemas } from "./client";

export type DocumentSummary = Schemas["DocumentSummary"];
export type DocumentDetail = Schemas["DocumentDetail"];
export type DocumentKind = DocumentDetail["kind"];
export type DocumentStatus = DocumentDetail["status"];
export type TagCount = Schemas["TagCount"];

export interface DocumentFilter {
  q?: string;
  tag?: string;
  kind?: DocumentKind;
  status?: DocumentStatus;
}

export const PAGE_SIZE = 24;
/** While a document is being read, its list and page ask again this often. */
const READING_POLL_MS = 3000;

const key = (spaceId: string | undefined) => ["spaces", spaceId, "documents"] as const;

/** The space's documents, newest first or best match first, page by page. */
export function useDocuments(
  spaceId: Ref<string | undefined>,
  filter: Ref<DocumentFilter>,
  size = PAGE_SIZE,
) {
  return useInfiniteQuery({
    queryKey: computed(() => [...key(spaceId.value), "list", filter.value, size]),
    enabled: () => spaceId.value !== undefined,
    initialPageParam: 0,
    queryFn: async ({ pageParam }) =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/documents", {
          params: {
            path: { spaceId: spaceId.value ?? "" },
            query: { ...clean(filter.value), page: pageParam, size },
          },
        }),
      ),
    getNextPageParam: (last, pages) =>
      pages.reduce((sum, page) => sum + page.items.length, 0) < last.total
        ? pages.length
        : undefined,
    refetchInterval: (query) =>
      query.state.data?.pages.some((page) =>
        page.items.some((item) => item.status === "PROCESSING"),
      )
        ? READING_POLL_MS
        : false,
  });
}

export function useDocument(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "detail", id.value]),
    enabled: () => spaceId.value !== undefined,
    retry: (count, error) => !(error instanceof ApiProblem && error.status === 404) && count < 2,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/documents/{documentId}", {
          params: { path: { spaceId: spaceId.value ?? "", documentId: id.value } },
        }),
      ),
    refetchInterval: (query) =>
      query.state.data?.status === "PROCESSING" ? READING_POLL_MS : false,
  });
}

export function useDocumentTags(spaceId: Ref<string | undefined>) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "tags"]),
    enabled: () => spaceId.value !== undefined,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/documents/tags", {
          params: { path: { spaceId: spaceId.value ?? "" } },
        }),
      ),
  });
}

function useDocumentMutation<A, R>(spaceId: Ref<string | undefined>, run: (args: A) => Promise<R>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: run,
    onSuccess: () => client.invalidateQueries({ queryKey: key(spaceId.value) }),
  });
}

export interface DocumentChange {
  title?: string;
  kind?: DocumentKind;
  tags?: string[];
}

export function useChangeDocument(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useDocumentMutation(spaceId, async (change: DocumentChange) =>
    unwrap(
      await api.PATCH("/api/spaces/{spaceId}/documents/{documentId}", {
        params: { path: { spaceId: spaceId.value ?? "", documentId: id.value } },
        body: change,
      }),
    ),
  );
}

export function useDeleteDocument(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useDocumentMutation(spaceId, async () => {
    unwrap(
      await api.DELETE("/api/spaces/{spaceId}/documents/{documentId}", {
        params: { path: { spaceId: spaceId.value ?? "", documentId: id.value } },
      }),
    );
  });
}

export function useReadAgain(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useDocumentMutation(spaceId, async () =>
    unwrap(
      await api.POST("/api/spaces/{spaceId}/documents/{documentId}/read", {
        params: { path: { spaceId: spaceId.value ?? "", documentId: id.value } },
      }),
    ),
  );
}

/** The original file, shown in the browser or (`download`) saved. */
export function fileUrl(spaceId: string, id: string, download = false): string {
  return `/api/spaces/${spaceId}/documents/${id}/file${download ? "?download=true" : ""}`;
}

/** The thumbnail; the reading time in the URL fetches a new one after "Read again". */
export function thumbnailUrl(
  spaceId: string,
  document: Pick<DocumentSummary, "id" | "processedAt">,
): string {
  const version = document.processedAt ? `?v=${encodeURIComponent(document.processedAt)}` : "";
  return `/api/spaces/${spaceId}/documents/${document.id}/thumbnail${version}`;
}

export type UploadState = "waiting" | "sending" | "added" | "duplicate" | "failed";

export interface Upload {
  key: number;
  name: string;
  size: number;
  state: UploadState;
  message?: string;
  documentId?: string;
}

/** At most this many files travel at once; the rest wait their turn. */
const PARALLEL_UPLOADS = 2;

/**
 * Sends files to the space one by one (two at a time) and keeps a list of how each went. A file already in the space
 * is not an error: its entry links to the document that has it.
 */
export function useUploads(spaceId: Ref<string | undefined>) {
  const client = useQueryClient();
  const uploads = reactive<Upload[]>([]);
  let next = 0;
  let running = 0;
  const files = new Map<number, File>();

  async function send(entry: Upload, file: File): Promise<void> {
    entry.state = "sending";
    try {
      const result = await api.POST("/api/spaces/{spaceId}/documents", {
        params: { path: { spaceId: spaceId.value ?? "" } },
        body: { file: "" },
        bodySerializer: () => {
          const form = new FormData();
          form.append("file", file, file.name);
          return form;
        },
      });
      if (result.response.ok && result.data) {
        entry.state = "added";
        entry.documentId = result.data.id;
        return;
      }
      const problem = toProblem(result.response, result.error);
      const existing = (result.error as { documentId?: unknown } | undefined)?.documentId;
      if (problem.code === "document-exists" && typeof existing === "string") {
        entry.state = "duplicate";
        entry.documentId = existing;
        entry.message = "Already in this space.";
        return;
      }
      entry.state = "failed";
      entry.message =
        result.response.status === 413
          ? "The file is larger than this server accepts."
          : problem.detail;
    } catch {
      entry.state = "failed";
      entry.message = "The upload stopped. Check the connection and try again.";
    }
  }

  function pump(): void {
    while (running < PARALLEL_UPLOADS) {
      const entry = uploads.find((upload) => upload.state === "waiting");
      const file = entry ? files.get(entry.key) : undefined;
      if (!entry || !file) return;
      running++;
      void send(entry, file).finally(() => {
        files.delete(entry.key);
        running--;
        void client.invalidateQueries({ queryKey: key(spaceId.value) });
        pump();
      });
    }
  }

  function add(list: Iterable<File>): void {
    for (const file of list) {
      const entry: Upload = { key: next++, name: file.name, size: file.size, state: "waiting" };
      files.set(entry.key, file);
      uploads.unshift(entry);
    }
    pump();
  }

  function clearFinished(): void {
    for (let i = uploads.length - 1; i >= 0; i--) {
      const state = uploads[i]?.state;
      if (state === "added" || state === "duplicate" || state === "failed") uploads.splice(i, 1);
    }
  }

  return { uploads, add, clearFinished };
}

function clean(filter: DocumentFilter): DocumentFilter {
  return Object.fromEntries(
    Object.entries(filter).filter(([, value]) => value !== undefined && value !== ""),
  );
}
