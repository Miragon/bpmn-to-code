import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { readdirSync } from "node:fs";
import { basename, dirname, join, relative } from "node:path";
import { test } from "node:test";

// Every file here breaks the rule it is named after, in a folder the rule applies to. `no-cycle-other` is a helper.
const violations = join(import.meta.dirname, "oxlint-violations");
const files = readdirSync(violations, { recursive: true }).filter((file) => file.endsWith(".js") && !file.endsWith("-other.js"));

const oxlint = join(import.meta.dirname, "node_modules/.bin/oxlint");
const config = join(import.meta.dirname, "../.oxlintrc.json");
const { stdout } = spawnSync(oxlint, ["-c", config, "--format", "json", violations], { encoding: "utf8" });
const { diagnostics } = JSON.parse(stdout);

for (const file of files) {
  const rule = basename(file, ".js");

  test(`${rule} reports ${dirname(file)}`, () => {
    const reported = diagnostics
      .filter(({ filename }) => relative(violations, join(process.cwd(), filename)) === file)
      .map(({ code }) => code);

    assert.ok(reported.some((code) => code.endsWith(`(${rule})`)), `reported only: ${reported.join(", ") || "nothing"}`);
  });
}
