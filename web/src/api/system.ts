import { useQuery } from "@tanstack/vue-query";
import { api } from "./client";

export function useSystemInfo() {
  return useQuery({
    queryKey: ["system", "info"],
    queryFn: async () => {
      const { data, error } = await api.GET("/api/system/info");
      if (error) throw new Error("The server did not answer.");
      return data;
    },
    // The status of OCR and the local AI can change while the app is open.
    staleTime: 60_000,
    refetchInterval: 60_000,
  });
}
