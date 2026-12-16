import { beforeEach, describe, expect, it } from "vitest";
import type { Me } from "@/api/account";
import { currentSpace, selectSpace } from "./space";

const me: Me = {
  id: "u1",
  email: "ada@example.test",
  displayName: "Ada",
  instanceAdmin: true,
  hasPassword: true,
  spaces: [
    { id: "s1", name: "Company", currency: "PLN", role: "EDITOR" },
    { id: "s2", name: "Home", currency: "PLN", role: "OWNER" },
  ],
};

describe("currentSpace", () => {
  beforeEach(() => localStorage.clear());

  it("is the selected space while the user belongs to it", () => {
    selectSpace("s2");
    expect(currentSpace(me)?.name).toBe("Home");
  });

  it("falls back to the first space when the selected one is gone", () => {
    selectSpace("gone");
    expect(currentSpace(me)?.name).toBe("Company");
  });

  it("is undefined when nobody is signed in", () => {
    expect(currentSpace(null)).toBeUndefined();
  });
});
