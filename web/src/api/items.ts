import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { computed, type Ref } from "vue";
import { ApiProblem, api, unwrap, type Schemas } from "./client";

export type ItemSummary = Schemas["ItemSummary"];
export type ItemDetail = Schemas["ItemDetail"];
export type ItemInput = Schemas["ItemInput"];
export type ExpenseInput = Schemas["ExpenseInput"];
export type ExpenseView = Schemas["ExpenseView"];
export type ItemCategory = ItemInput["category"];
export type DepreciationMethod = ItemInput["depreciation"];
export type ExpenseCategory = ExpenseInput["category"];
export type ItemTotals = Schemas["Totals"];

export interface ItemFilter {
  q?: string;
  category?: ItemCategory;
  /** Items this document is linked to. */
  document?: string;
}

const key = (spaceId: string | undefined) => ["spaces", spaceId, "items"] as const;

function clean(filter: ItemFilter): ItemFilter {
  return Object.fromEntries(
    Object.entries(filter).filter(([, value]) => value !== undefined && value !== ""),
  );
}

export function useItems(spaceId: Ref<string | undefined>, filter: Ref<ItemFilter>) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "list", filter.value]),
    enabled: () => spaceId.value !== undefined,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/items", {
          params: { path: { spaceId: spaceId.value ?? "" }, query: clean(filter.value) },
        }),
      ),
  });
}

export function useItem(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "detail", id.value]),
    enabled: () => spaceId.value !== undefined && id.value !== "",
    retry: (count, error) => !(error instanceof ApiProblem && error.status === 404) && count < 2,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/items/{itemId}", {
          params: { path: { spaceId: spaceId.value ?? "", itemId: id.value } },
        }),
      ),
  });
}

/** What the items still owned are worth and cost a year, for the overview. */
export function useItemTotals(spaceId: Ref<string | undefined>) {
  return useQuery({
    queryKey: computed(() => [...key(spaceId.value), "totals"]),
    enabled: () => spaceId.value !== undefined,
    queryFn: async () =>
      unwrap(
        await api.GET("/api/spaces/{spaceId}/items/totals", {
          params: { path: { spaceId: spaceId.value ?? "" } },
        }),
      ),
  });
}

/** A change to the space's items: every list, total and item page asks again afterwards. */
function useItemMutation<A, R>(spaceId: Ref<string | undefined>, run: (args: A) => Promise<R>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: run,
    onSuccess: () => client.invalidateQueries({ queryKey: key(spaceId.value) }),
  });
}

export function useCreateItem(spaceId: Ref<string | undefined>) {
  return useItemMutation(spaceId, async (body: ItemInput) =>
    unwrap(
      await api.POST("/api/spaces/{spaceId}/items", {
        params: { path: { spaceId: spaceId.value ?? "" } },
        body,
      }),
    ),
  );
}

export function useChangeItem(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useItemMutation(spaceId, async (body: ItemInput) =>
    unwrap(
      await api.PUT("/api/spaces/{spaceId}/items/{itemId}", {
        params: { path: { spaceId: spaceId.value ?? "", itemId: id.value } },
        body,
      }),
    ),
  );
}

export function useDeleteItem(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useItemMutation(spaceId, async () => {
    unwrap(
      await api.DELETE("/api/spaces/{spaceId}/items/{itemId}", {
        params: { path: { spaceId: spaceId.value ?? "", itemId: id.value } },
      }),
    );
  });
}

export function useAddExpense(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useItemMutation(spaceId, async (body: ExpenseInput) =>
    unwrap(
      await api.POST("/api/spaces/{spaceId}/items/{itemId}/expenses", {
        params: { path: { spaceId: spaceId.value ?? "", itemId: id.value } },
        body,
      }),
    ),
  );
}

export function useChangeExpense(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useItemMutation(spaceId, async (args: { expenseId: string; body: ExpenseInput }) =>
    unwrap(
      await api.PUT("/api/spaces/{spaceId}/items/{itemId}/expenses/{expenseId}", {
        params: {
          path: { spaceId: spaceId.value ?? "", itemId: id.value, expenseId: args.expenseId },
        },
        body: args.body,
      }),
    ),
  );
}

export function useDeleteExpense(spaceId: Ref<string | undefined>, id: Ref<string>) {
  return useItemMutation(spaceId, async (expenseId: string) =>
    unwrap(
      await api.DELETE("/api/spaces/{spaceId}/items/{itemId}/expenses/{expenseId}", {
        params: { path: { spaceId: spaceId.value ?? "", itemId: id.value, expenseId } },
      }),
    ),
  );
}
