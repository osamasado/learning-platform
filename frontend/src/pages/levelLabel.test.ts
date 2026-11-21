import { describe, expect, it } from "vitest";
import type { I18n } from "../i18n/I18nContext";
import { levelLabel } from "./levelLabel";

const t = ((key: string) => `t:${key}`) as I18n["t"];

describe("levelLabel", () => {
  it("translates the catalog levels, ignoring case", () => {
    expect(levelLabel("beginner", t)).toBe("t:level.beginner");
    expect(levelLabel("Intermediate", t)).toBe("t:level.intermediate");
    expect(levelLabel("ADVANCED", t)).toBe("t:level.advanced");
  });

  it("shows any other level as the API sent it", () => {
    expect(levelLabel("A1", t)).toBe("A1");
  });
});
