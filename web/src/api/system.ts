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
    staleTime: Infinity,
  });
}
