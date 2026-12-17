import { useQuery } from "@tanstack/vue-query";
import { api, unwrap, type Schemas } from "./client";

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

export type ServerLog = Schemas["LogView"];
export type LogLine = ServerLog["lines"][number];
export type LogLevel = "TRACE" | "DEBUG" | "INFO" | "WARN" | "ERROR";

/** The latest lines of the server's log (administrators only), the newest `limit` at or above `level`. */
export async function fetchServerLog(query: {
  level: LogLevel;
  contains?: string;
  after?: number;
  limit?: number;
}): Promise<ServerLog> {
  return unwrap(await api.GET("/api/system/logs", { params: { query } }));
}
