/** Where to go after signing in: only a path of this app, never another site (`//evil.test`). */
export function safeNext(next: unknown): string {
  if (typeof next !== "string") return "/";
  return next.startsWith("/") && !next.startsWith("//") && !next.startsWith("/\\") ? next : "/";
}
