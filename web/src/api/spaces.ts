import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import type { Ref } from "vue";
import { api, unwrap, type Schemas } from "./client";
import { ME_KEY, type Role } from "./account";

export type Member = Schemas["MemberView"];
export type Invitation = Schemas["InvitationView"];
export type ApiToken = Schemas["TokenView"];

const path = (spaceId: string) => ({ params: { path: { spaceId } } });

export function useMembers(spaceId: Ref<string | undefined>) {
  return useQuery({
    queryKey: ["spaces", spaceId, "members"],
    enabled: () => spaceId.value !== undefined,
    queryFn: async () =>
      unwrap(await api.GET("/api/spaces/{spaceId}/members", path(spaceId.value ?? ""))),
  });
}

export function useInvitations(spaceId: Ref<string | undefined>, enabled: () => boolean) {
  return useQuery({
    queryKey: ["spaces", spaceId, "invitations"],
    enabled: () => spaceId.value !== undefined && enabled(),
    queryFn: async () =>
      unwrap(await api.GET("/api/spaces/{spaceId}/invitations", path(spaceId.value ?? ""))),
  });
}

/** Every change to a space refreshes the user's list of spaces and that space's lists. */
function useSpaceMutation<A, R>(run: (args: A) => Promise<R>) {
  const client = useQueryClient();
  return useMutation({
    mutationFn: run,
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: ME_KEY });
      void client.invalidateQueries({ queryKey: ["spaces"] });
    },
  });
}

export const useCreateSpace = () =>
  useSpaceMutation(async (body: Schemas["SpaceRequest"]) =>
    unwrap(await api.POST("/api/spaces", { body })),
  );

export const useUpdateSpace = () =>
  useSpaceMutation(async ({ spaceId, ...body }: { spaceId: string } & Schemas["SpaceChange"]) =>
    unwrap(await api.PATCH("/api/spaces/{spaceId}", { ...path(spaceId), body })),
  );

export const useDeleteSpace = () =>
  useSpaceMutation(async (spaceId: string) =>
    unwrap(await api.DELETE("/api/spaces/{spaceId}", path(spaceId))),
  );

export const useLeaveSpace = () =>
  useSpaceMutation(async (spaceId: string) =>
    unwrap(await api.DELETE("/api/spaces/{spaceId}/membership", path(spaceId))),
  );

export const useChangeRole = () =>
  useSpaceMutation(
    async ({ spaceId, userId, role }: { spaceId: string; userId: string; role: Role }) =>
      unwrap(
        await api.PATCH("/api/spaces/{spaceId}/members/{userId}", {
          params: { path: { spaceId, userId } },
          body: { role },
        }),
      ),
  );

export const useRemoveMember = () =>
  useSpaceMutation(async ({ spaceId, userId }: { spaceId: string; userId: string }) =>
    unwrap(
      await api.DELETE("/api/spaces/{spaceId}/members/{userId}", {
        params: { path: { spaceId, userId } },
      }),
    ),
  );

export const useInvite = () =>
  useSpaceMutation(async ({ spaceId, role }: { spaceId: string; role: Role }) =>
    unwrap(
      await api.POST("/api/spaces/{spaceId}/invitations", { ...path(spaceId), body: { role } }),
    ),
  );

export const useWithdrawInvitation = () =>
  useSpaceMutation(async ({ spaceId, invitationId }: { spaceId: string; invitationId: string }) =>
    unwrap(
      await api.DELETE("/api/spaces/{spaceId}/invitations/{invitationId}", {
        params: { path: { spaceId, invitationId } },
      }),
    ),
  );

export function useTokens() {
  return useQuery({
    queryKey: ["me", "tokens"],
    queryFn: async () => unwrap(await api.GET("/api/me/tokens")),
  });
}

export function useCreateToken() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (body: Schemas["TokenRequest"]) =>
      unwrap(await api.POST("/api/me/tokens", { body })),
    onSuccess: () => client.invalidateQueries({ queryKey: ["me", "tokens"] }),
  });
}

export function useRevokeToken() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (tokenId: string) =>
      unwrap(await api.DELETE("/api/me/tokens/{tokenId}", { params: { path: { tokenId } } })),
    onSuccess: () => client.invalidateQueries({ queryKey: ["me", "tokens"] }),
  });
}
