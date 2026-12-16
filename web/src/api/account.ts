import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { ApiProblem, api, unwrap, type Schemas } from "./client";

export type Me = Schemas["Me"];
export type SpaceView = Schemas["SpaceView"];
export type Role = SpaceView["role"];

export const ME_KEY = ["me"] as const;

/** The signed-in user, or `null` when nobody is (401). */
export async function fetchMe(): Promise<Me | null> {
  const result = await api.GET("/api/me");
  if (result.response.status === 401) return null;
  return unwrap(result);
}

export function useMe() {
  return useQuery({ queryKey: ME_KEY, queryFn: fetchMe, staleTime: 60_000 });
}

export function useAuthOptions() {
  return useQuery({
    queryKey: ["auth", "options"],
    queryFn: async () => unwrap(await api.GET("/api/auth/options")),
    staleTime: Infinity,
  });
}

export function useSignIn() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (body: Schemas["LoginRequest"]) =>
      unwrap(await api.POST("/api/auth/login", { body })),
    onSuccess: (me) => client.setQueryData(ME_KEY, me),
  });
}

export function useSignUp() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (body: Schemas["SignupRequest"]) =>
      unwrap(await api.POST("/api/auth/signup", { body })),
    onSuccess: (me) => {
      client.setQueryData(ME_KEY, me);
      void client.invalidateQueries({ queryKey: ["auth", "options"] });
    },
  });
}

export function useSignOut() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async () => unwrap(await api.POST("/api/auth/logout")),
    onSettled: () => {
      client.clear();
      client.setQueryData(ME_KEY, null);
    },
  });
}

export function useRename() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (displayName: string) =>
      unwrap(await api.PATCH("/api/me", { body: { displayName } })),
    onSuccess: (me) => client.setQueryData(ME_KEY, me),
  });
}

export function useChangePassword() {
  return useMutation({
    mutationFn: async (body: Schemas["PasswordChange"]) =>
      unwrap(await api.PUT("/api/me/password", { body })),
  });
}

export function useInvitation(token: () => string) {
  return useQuery({
    queryKey: ["invitation", token],
    enabled: () => token() !== "",
    queryFn: async () => {
      const result = await api.GET("/api/invitations/{token}", {
        params: { path: { token: token() } },
      });
      if (result.response.status === 404) return null;
      return unwrap(result);
    },
    retry: false,
  });
}

export function useAcceptInvitation() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (token: string) =>
      unwrap(await api.POST("/api/invitations/{token}/accept", { params: { path: { token } } })),
    onSuccess: () => client.invalidateQueries({ queryKey: ME_KEY }),
  });
}

export function isProblem(error: unknown, code: string): boolean {
  return error instanceof ApiProblem && error.code === code;
}
