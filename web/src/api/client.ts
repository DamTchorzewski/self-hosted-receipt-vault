import createClient from "openapi-fetch";
import type { paths } from "./schema";

/**
 * The typed API client. `schema.d.ts` is generated from the backend's OpenAPI contract (`pnpm api:contract`),
 * so a renamed field breaks the type check instead of the page.
 */
export const api = createClient<paths>({ baseUrl: "/", credentials: "same-origin" });
