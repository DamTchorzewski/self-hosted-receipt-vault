import { useMutation, useQuery, useQueryClient } from "@tanstack/vue-query";
import { api, unwrap, type Schemas } from "./client";

export type NotificationSettings = Schemas["SettingsView"];
export type NotificationSettingsInput = Schemas["SettingsInput"];
export type Channel = Schemas["ChannelView"];
export type ChannelInput = Schemas["ChannelInput"];
export type Delivery = Schemas["DeliveryView"];

const KEY = ["me", "notifications"] as const;

export function useNotificationSettings() {
  return useQuery({
    queryKey: [...KEY, "settings"],
    queryFn: async () => unwrap(await api.GET("/api/me/notifications/settings")),
  });
}

export function useSaveNotificationSettings() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (body: NotificationSettingsInput) =>
      unwrap(await api.PUT("/api/me/notifications/settings", { body })),
    onSuccess: (saved) => client.setQueryData([...KEY, "settings"], saved),
  });
}

export function useChannels() {
  return useQuery({
    queryKey: [...KEY, "channels"],
    queryFn: async () => unwrap(await api.GET("/api/me/notifications/channels")),
  });
}

export function useAddChannel() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (body: ChannelInput) =>
      unwrap(await api.POST("/api/me/notifications/channels", { body })),
    onSuccess: () => client.invalidateQueries({ queryKey: [...KEY, "channels"] }),
  });
}

export function useDeleteChannel() {
  const client = useQueryClient();
  return useMutation({
    mutationFn: async (channelId: string) => {
      unwrap(
        await api.DELETE("/api/me/notifications/channels/{channelId}", {
          params: { path: { channelId } },
        }),
      );
    },
    onSuccess: () => client.invalidateQueries({ queryKey: [...KEY, "channels"] }),
  });
}

export function useTestChannel() {
  return useMutation({
    mutationFn: async (channelId: string) =>
      unwrap(
        await api.POST("/api/me/notifications/channels/{channelId}/test", {
          params: { path: { channelId } },
        }),
      ),
  });
}

export function useDeliveries() {
  return useQuery({
    queryKey: [...KEY, "deliveries"],
    queryFn: async () =>
      unwrap(
        await api.GET("/api/me/notifications/deliveries", { params: { query: { limit: 30 } } }),
      ),
  });
}
