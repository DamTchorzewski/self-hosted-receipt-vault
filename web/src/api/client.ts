import createClient, { type Middleware } from "openapi-fetch";
import type { components, paths } from "./schema";

export type Schemas = components["schemas"];

/**
 * A problem the API answered (RFC 9457). `code` is what the page switches on, `detail` is shown to the user.
 */
export class ApiProblem extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    readonly detail: string,
  ) {
    super(detail);
    this.name = "ApiProblem";
  }
}

export function readCookie(name: string): string | undefined {
  return document.cookie
    .split("; ")
    .find((entry) => entry.startsWith(`${name}=`))
    ?.slice(name.length + 1);
}

/** The double-submit CSRF defence: the API sets XSRF-TOKEN, every write echoes it in a header. */
const xsrf: Middleware = {
  onRequest({ request }) {
    if (request.method !== "GET" && request.method !== "HEAD") {
      const token = readCookie("XSRF-TOKEN");
      if (token) request.headers.set("X-XSRF-TOKEN", decodeURIComponent(token));
    }
    return request;
  },
};

/**
 * The typed API client. `schema.d.ts` is generated from the backend's OpenAPI contract (`pnpm api:contract`),
 * so a renamed field breaks the type check instead of the page.
 */
export const api = createClient<paths>({ baseUrl: "/", credentials: "same-origin" });
api.use(xsrf);

/** Turns an openapi-fetch result into its data, or throws the API's problem. */
export function unwrap<T>(result: { data?: T; error?: unknown; response: Response }): T {
  if (result.error !== undefined || !result.response.ok) {
    throw toProblem(result.response, result.error);
  }
  return result.data as T;
}

export function toProblem(response: Response, error: unknown): ApiProblem {
  const body = (error ?? {}) as { code?: unknown; detail?: unknown; title?: unknown };
  const code = typeof body.code === "string" ? body.code : `http-${response.status}`;
  const detail =
    typeof body.detail === "string"
      ? body.detail
      : typeof body.title === "string"
        ? body.title
        : "The server could not do that. Try again in a moment.";
  return new ApiProblem(response.status, code, detail);
}

/** Field-by-field messages of a 400 from Bean Validation are not shown one by one; this gives one line. */
export function problemMessage(error: unknown): string {
  if (error instanceof ApiProblem) {
    return error.status === 400 && error.code === "http-400"
      ? "Some fields are not filled in correctly."
      : error.detail;
  }
  return "The server did not answer. Check the connection and try again.";
}
