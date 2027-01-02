#!/usr/bin/env node
// Validates the machine-checkable claims in AGENTS.md and the docs/ files in
// RULE_FILES against this repo.
//
// Why this exists: AGENTS.md section 6.8 says "Nothing validates this file but
// a human", and that is how the file drifted twice already (a stale
// "no CONTRIBUTING.md" claim, and two counts that no longer matched the code).
// This script turns every claim that a machine can check into an assertion, so
// a wrong edit fails CI instead of misleading the next agent that reads it.
//
// Usage:
//   node scripts/check-agents-md.mjs            # check, exit 1 on any failure
//   node scripts/check-agents-md.mjs --verbose  # also print passing claims
//
// Exit codes: 0 all checked claims hold, 1 at least one claim is wrong,
// 2 the script itself could not run (missing repo file it needs to read).
//
// A claim that cannot be checked mechanically is reported as SKIP with the
// reason, never silently dropped. If you add a checkable claim to AGENTS.md,
// add it here in the same PR.

import { readFileSync, existsSync, readdirSync } from "node:fs";
import { execFileSync } from "node:child_process";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const ROOT = join(dirname(fileURLToPath(import.meta.url)), "..");
const VERBOSE = process.argv.includes("--verbose");

// ---------------------------------------------------------------------------
// helpers
// ---------------------------------------------------------------------------

function read(rel) {
  return readFileSync(join(ROOT, rel), "utf8");
}

// AGENTS.md holds the rules; the screen detail and the owner's decisions live
// in docs/. A claim may stand in any of them, so every check reads all of
// them. AGENTS.md comes first, so its number wins when a count appears twice.
const RULE_FILES = ["AGENTS.md", "docs/SCREENS.md", "docs/DECISIONS.md", "docs/DESIGN.md", "docs/BUILD.md"];

function readRules() {
  return RULE_FILES.map(read).join("\n");
}

function exists(rel) {
  return existsSync(join(ROOT, rel));
}

// Runs a program with an argument array. Never a shell string.
//
// Why: execSync(cmd) hands the string to a shell, and the shell differs per
// platform. On Windows that is cmd.exe, where single quotes are not quoting
// characters at all, so `grep -rnE 'a|b' .` reaches cmd.exe with a bare `|`
// and gets split into two commands. The same string under /bin/sh or bash
// works, which is why this check passed on Linux CI and failed on Windows.
// execFileSync spawns the program directly with no shell in between, so
// quoting and metacharacters behave identically on Windows, macOS and Linux.
function run(file, args) {
  try {
    return execFileSync(file, args, {
      cwd: ROOT,
      encoding: "utf8",
      stdio: ["ignore", "pipe", "ignore"],
      maxBuffer: 32 * 1024 * 1024,
    });
  } catch (err) {
    // A non-zero exit is a normal answer here (grep exits 1 when it finds
    // nothing), so return whatever was written to stdout instead of throwing.
    return (err && err.stdout ? err.stdout.toString() : "") || "";
  }
}

// Every file under `dir` (relative to ROOT), recursively. Symlinks are not
// followed and .git is skipped, matching `grep -r`.
function walkFiles(dir, { exts = null } = {}) {
  const out = [];
  if (!existsSync(join(ROOT, dir))) return out;
  const walk = (rel) => {
    for (const entry of readdirSync(join(ROOT, rel), { withFileTypes: true })) {
      if (entry.name === ".git") continue;
      const p = `${rel}/${entry.name}`;
      if (entry.isDirectory()) walk(p);
      else if (entry.isFile() && (!exts || exts.some((e) => entry.name.endsWith(e)))) out.push(p);
    }
  };
  walk(dir);
  return out;
}

// Counts lines matching `re` across every file under `dirs`.
// Equivalent to `grep -rnE <pattern> <dirs> | wc -l`.
// `re` must not carry the /g flag: .test() is stateful with it.
function grepLineCount(re, dirs, { exts = null } = {}) {
  let n = 0;
  for (const dir of dirs) {
    for (const f of walkFiles(dir, { exts })) {
      for (const line of readFileSync(join(ROOT, f), "utf8").split("\n")) {
        if (re.test(line)) n += 1;
      }
    }
  }
  return n;
}

// Counts every occurrence of a literal string across every file under `dirs`.
// Equivalent to `grep -roF <literal> <dirs> | wc -l`.
function grepOccurrences(literal, dirs) {
  let n = 0;
  for (const dir of dirs) {
    for (const f of walkFiles(dir)) {
      const src = readFileSync(join(ROOT, f), "utf8");
      let i = 0;
      while ((i = src.indexOf(literal, i)) !== -1) {
        n += 1;
        i += literal.length;
      }
    }
  }
  return n;
}

// Files under `dir` whose content matches `re`. Equivalent to `grep -rlE`.
function grepFiles(re, dir) {
  return walkFiles(dir).filter((f) => re.test(readFileSync(join(ROOT, f), "utf8")));
}

function countFiles(dir, ext) {
  if (!exists(dir)) return 0;
  let n = 0;
  const walk = (d) => {
    for (const entry of readdirSync(join(ROOT, d), { withFileTypes: true })) {
      const p = `${d}/${entry.name}`;
      if (entry.isDirectory()) walk(p);
      else if (entry.name.endsWith(ext)) n += 1;
    }
  };
  walk(dir);
  return n;
}

// ---------------------------------------------------------------------------
// claim registry
// ---------------------------------------------------------------------------

const claims = [];

// section: the AGENTS.md section the claim lives in, so a failure points at it.
// text: the claim, short enough to read in a CI log.
// fn: returns { ok, expected, actual } or { skip: "reason" }.
function claim(section, text, fn) {
  claims.push({ section, text, fn });
}

function eq(expected, actual) {
  return { ok: expected === actual, expected, actual };
}

function has(rel, needle) {
  if (!exists(rel)) return { ok: false, expected: `${rel} contains ${needle}`, actual: `${rel} missing` };
  const found = read(rel).includes(needle);
  return { ok: found, expected: `${rel} contains ${JSON.stringify(needle)}`, actual: found ? "found" : "not found" };
}

function absent(rel) {
  const there = exists(rel);
  return { ok: !there, expected: `${rel} absent`, actual: there ? "present" : "absent" };
}

function present(rel) {
  const there = exists(rel);
  return { ok: there, expected: `${rel} present`, actual: there ? "present" : "absent" };
}

// Reads the number AGENTS.md itself claims, so the script never hardcodes a
// count that then drifts on its own. `pattern` must have one capture group
// holding the digits or an English number word.
const NUMBER_WORDS = {
  one: 1, two: 2, three: 3, four: 4, five: 5, six: 6, seven: 7, eight: 8,
  nine: 9, ten: 10, eleven: 11, twelve: 12,
};

function claimedNumber(pattern) {
  const src = readRules();
  const m = src.match(pattern);
  if (!m) return null;
  const raw = m[1].trim().toLowerCase();
  if (/^\d+$/.test(raw)) return Number(raw);
  if (raw in NUMBER_WORDS) return NUMBER_WORDS[raw];
  return null;
}

// Compares a number written in AGENTS.md against the repo's real value.
// `label` names the claim for the log; `pattern` finds the claimed digits.
function numberClaim(label, pattern, actualFn) {
  const claimed = claimedNumber(pattern);
  if (claimed === null) {
    return {
      ok: false,
      expected: `AGENTS.md states ${label}`,
      actual: "the sentence was not found in AGENTS.md, so the claim cannot be checked",
    };
  }
  const actual = actualFn();
  return {
    ok: claimed === actual,
    expected: `AGENTS.md says ${claimed}`,
    actual: `${actual} in the repo`,
  };
}

// ---------------------------------------------------------------------------
// Section 1: Shape
// ---------------------------------------------------------------------------

claim("1", 'rootProject.name = "DuaGenAI" in settings.gradle.kts', () =>
  has("settings.gradle.kts", 'rootProject.name = "DuaGenAI"'),
);

claim("1", "one Gradle module, :app, and no other include()", () => {
  const src = read("settings.gradle.kts");
  const includes = [...src.matchAll(/^\s*include\(([^)]*)\)/gm)].map((m) =>
    m[1].trim().replace(/["']/g, ""),
  );
  return eq(":app", includes.join(" | "));
});

claim("1", "no android/ directory at the repo root", () => absent("android"));

claim("1", "applicationId is ai.krfbrothers.dua", () =>
  has("app/build.gradle.kts", 'applicationId = "ai.krfbrothers.dua"'),
);

claim("1", "namespace is ai.duagenai.design", () =>
  has("app/build.gradle.kts", 'namespace = "ai.duagenai.design"'),
);

claim("1", "Kotlin file count under app/src/main/java matches AGENTS.md", () =>
  numberClaim("the Kotlin file count", /(\d+) Kotlin files sit under `app\/src\/main\/java`/, () =>
    countFiles("app/src/main/java", ".kt"),
  ),
);

claim("1", "screens/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the screens/ count", /(\d+) in `screens\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/screens", ".kt"),
  ),
);

claim("1", "data/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the data/ count", /(\d+) in `data\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/data", ".kt"),
  ),
);

claim("1", "core/designsystem/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the core/designsystem/ count", /(\d+) in `core\/designsystem\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/core/designsystem", ".kt"),
  ),
);

claim("1", "core/ui/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the core/ui/ count", /(\d+) in `core\/ui\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/core/ui", ".kt"),
  ),
);

claim("1", "core/di/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the core/di/ count", /(\d+) in `core\/di\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/core/di", ".kt"),
  ),
);

claim("1", "feature/chat/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the feature/chat/ count", /(\d+) in `feature\/chat\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/feature/chat", ".kt"),
  ),
);

claim("1", "feature/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the feature/ count", /(\d+) in `feature\/` \(/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/feature", ".kt"),
  ),
);

claim("1", "feature/home/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the feature/home/ count", /(\d+) in `feature\/home\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/feature/home", ".kt"),
  ),
);

claim("1", "feature/agents/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the feature/agents/ count", /(\d+) in `feature\/agents\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/feature/agents", ".kt"),
  ),
);

claim("1", "feature/memory/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the feature/memory/ count", /(\d+) in `feature\/memory\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/feature/memory", ".kt"),
  ),
);

claim("1", "feature/artifacts/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the feature/artifacts/ count", /(\d+) in `feature\/artifacts\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/feature/artifacts", ".kt"),
  ),
);

claim("1", "feature/settings/ Kotlin file count matches AGENTS.md", () =>
  numberClaim("the feature/settings/ count", /(\d+) in `feature\/settings\/`/, () =>
    countFiles("app/src/main/java/ai/duagenai/design/feature/settings", ".kt"),
  ),
);

// A new docs table row must point at a file that exists, or an agent is sent to
// read nothing.
claim("1", "every docs/ file AGENTS.md points at exists", () => {
  const missing = [...new Set(read("AGENTS.md").match(/docs\/\w+\.md/g) || [])].filter((f) => !exists(f));
  return { ok: missing.length === 0, expected: "every docs/ path exists", actual: missing.join(", ") || "holds" };
});

// The per-folder checks above name single folders. This one covers every count
// in docs/SCREENS.md, Where things are, and fails when a folder under core/ or feature/ is
// missing from it, which is how feature/voice/ stayed at 3 while it held 6.
claim("1", "every folder count in docs/SCREENS.md matches the repo, with no folder left out", () => {
  const base = "app/src/main/java/ai/duagenai/design/";
  const stated = new Map(
    [...readRules().matchAll(/(\d+) in `((?:core|feature)\/\w+|nav)\/`/g)].map((m) => [m[2], Number(m[1])]),
  );
  const real = ["core", "feature"].flatMap((top) =>
    readdirSync(join(ROOT, base + top), { withFileTypes: true })
      .filter((e) => e.isDirectory() && countFiles(`${base}${top}/${e.name}`, ".kt") > 0)
      .map((e) => `${top}/${e.name}`),
  );
  const wrong = [...new Set([...real, "nav", ...stated.keys()])]
    .filter((d) => stated.get(d) !== countFiles(base + d, ".kt"))
    .map((d) => `${d}: says ${stated.get(d) ?? "nothing"}, has ${countFiles(base + d, ".kt")}`);
  return { ok: wrong.length === 0, expected: "every folder listed with its real count", actual: wrong.join("; ") || "holds" };
});

// "`Name` in `File.kt`" is how the rules cite code, so the name must be in it.
claim("6.7", "every `Name` in `File.kt` citation names a file that holds that name", () => {
  const files = [...walkFiles("app/src/main", { exts: [".kt"] }), ...walkFiles("app/src/test", { exts: [".kt"] })];
  const wrong = [];
  let seen = 0;
  for (const m of readRules().matchAll(/`(\w+)`(?: \([^()]*\))? in `([\w./]+\.kt)`/g)) {
    seen += 1;
    const hits = files.filter((f) => f.endsWith(`/${m[2]}`));
    if (!hits.some((f) => new RegExp(`\\b${m[1]}\\b`).test(read(f)))) wrong.push(`${m[1]} in ${m[2]}`);
  }
  return {
    ok: seen > 0 && wrong.length === 0,
    expected: "every cited name is in its file",
    actual: wrong.join("; ") || `${seen} citations hold`,
  };
});

claim("1", "TabViewModelSupport.kt exists under core/common/", () =>
  present("app/src/main/java/ai/duagenai/design/core/common/TabViewModelSupport.kt"),
);

claim("1", "HomeRoute, AgentsRoute, MemoryRoute and ArtifactsRoute collect uiState with collectAsStateWithLifecycle", () => {
  const files = [
    "app/src/main/java/ai/duagenai/design/feature/home/ui/HomeRoute.kt",
    "app/src/main/java/ai/duagenai/design/feature/agents/ui/AgentsRoute.kt",
    "app/src/main/java/ai/duagenai/design/feature/memory/ui/MemoryRoute.kt",
    "app/src/main/java/ai/duagenai/design/feature/artifacts/ui/ArtifactsRoute.kt",
  ];
  const missing = files.filter((f) => !read(f).includes("collectAsStateWithLifecycle()"));
  return {
    ok: missing.length === 0,
    expected: "all four tab Routes call collectAsStateWithLifecycle()",
    actual: missing.length === 0 ? "present" : "missing in " + missing.join(", "),
  };
});

claim("1", "the HOME, AGENTS, MEMORY and ARTIFACTS destinations render their Route composables", () => {
  // Tab entries moved from feature/home/navigation/HomeEntries.kt into feature/<name>/navigation/.
  const featRoot = "app/src/main/java/ai/duagenai/design/feature";
  const navFiles = readdirSync(join(ROOT, featRoot), { withFileTypes: true })
    .filter((e) => e.isDirectory() && existsSync(join(ROOT, featRoot, e.name, "navigation")))
    .flatMap((e) => readdirSync(join(ROOT, featRoot, e.name, "navigation")).map((f) => read(featRoot + "/" + e.name + "/navigation/" + f)));
  const src = navFiles.join("\n");
  const ok = src.includes("HomeRoute(") && src.includes("AgentsRoute(") && src.includes("MemoryRoute(") && src.includes("ArtifactsRoute(");
  return { ok, expected: "MainTabEntries delegates the four tabs to *Route", actual: ok ? "present" : "missing" };
});

claim("1", "AppContainer registers the four tab ViewModels", () => {
  const src = read("app/src/main/java/ai/duagenai/design/DuaGenAIApplication.kt");
  const ok = src.includes("initializer { HomeViewModel.create(this) }") &&
    src.includes("initializer { AgentsViewModel.create(this) }") &&
    src.includes("initializer { MemoryViewModel.create(this) }") &&
    src.includes("initializer { ArtifactsViewModel.create(this) }");
  return { ok, expected: "Home, Agents, Memory, Artifacts ViewModels in viewModelFactory", actual: ok ? "present" : "missing" };
});

claim("1", "tab ViewModels bind the current repository instead of holding a stale one", () => {
  const files = [
    "app/src/main/java/ai/duagenai/design/feature/home/ui/HomeViewModel.kt",
    "app/src/main/java/ai/duagenai/design/feature/agents/ui/AgentsViewModel.kt",
    "app/src/main/java/ai/duagenai/design/feature/memory/ui/MemoryViewModel.kt",
    "app/src/main/java/ai/duagenai/design/feature/artifacts/ui/ArtifactsViewModel.kt",
  ];
  const missing = files.filter((f) => !read(f).includes("fun bind"));
  return {
    ok: missing.length === 0,
    expected: "bind() on all four tab ViewModels",
    actual: missing.length === 0 ? "present" : "missing in " + missing.join(", "),
  };
});

claim("1", "SettingsRoute, ProfileRoute, AppearanceRoute and NotificationsRoute collect uiState with collectAsStateWithLifecycle", () => {
  const files = [
    "app/src/main/java/ai/duagenai/design/feature/settings/ui/SettingsRoute.kt",
  ];
  const src = read(files[0]);
  const ok = src.includes("fun SettingsRoute(") &&
    src.includes("fun ProfileRoute(") &&
    src.includes("fun AppearanceRoute(") &&
    src.includes("fun NotificationsRoute(") &&
    (src.match(/collectAsStateWithLifecycle\(\)/g) || []).length >= 4;
  return {
    ok,
    expected: "all four settings Routes call collectAsStateWithLifecycle()",
    actual: ok ? "present" : "missing",
  };
});

claim("1", "the SETTINGS, PROFILE, APPEARANCE and NOTIFICATIONS destinations render their Route composables", () => {
  // The settings entries moved from feature/settings/navigation/SettingsScreenEntries.kt into feature/settings/navigation/.
  const navDir = "app/src/main/java/ai/duagenai/design/feature/settings/navigation";
  const src = [
    ...(existsSync(join(ROOT, navDir)) ? readdirSync(join(ROOT, navDir)).map((f) => read(navDir + "/" + f)) : []),
  ].join("\n");
  const ok = src.includes("SettingsRoute(") && src.includes("ProfileRoute(") &&
    src.includes("AppearanceRoute(") && src.includes("NotificationsRoute(");
  return { ok, expected: "SettingsEntries delegates the four settings destinations to *Route", actual: ok ? "present" : "missing" };
});

claim("1", "AppContainer registers SettingsViewModel", () =>
  has("app/src/main/java/ai/duagenai/design/DuaGenAIApplication.kt", "initializer { SettingsViewModel.create(this) }"),
);

claim("1", "SettingsViewModel exposes StateFlow<SettingsUiState> and a Channel-backed event flow", () => {
  const src = read("app/src/main/java/ai/duagenai/design/feature/settings/ui/SettingsViewModel.kt");
  const ok = src.includes("class SettingsViewModel(") &&
    src.includes("StateFlow<SettingsUiState>") &&
    src.includes("Channel<SettingsUiEvent>(Channel.BUFFERED)") &&
    src.includes("receiveAsFlow()") &&
    src.includes("CancellationException");
  return { ok, expected: "SettingsViewModel with StateFlow, Channel events, CancellationException rethrow", actual: ok ? "present" : "missing" };
});

claim("1", "ChatViewModel exposes StateFlow<ChatUiState> and a Channel-backed event flow", () => {
  const src = read("app/src/main/java/ai/duagenai/design/feature/chat/ui/ChatViewModel.kt");
  const ok = src.includes("class ChatViewModel(") &&
    src.includes("StateFlow<ChatUiState>") &&
    src.includes("Channel<ChatUiEvent>(Channel.BUFFERED)") &&
    src.includes("receiveAsFlow()");
  return { ok, expected: "ChatViewModel with StateFlow<ChatUiState> and Channel<ChatUiEvent>", actual: ok ? "present" : "missing" };
});

claim("1", "ChatRoute collects uiState with collectAsStateWithLifecycle", () =>
  has("app/src/main/java/ai/duagenai/design/feature/chat/ui/ChatRoute.kt", "collectAsStateWithLifecycle()"),
);

claim("1", "the CHAT destination renders ChatRoute", () =>
  has("app/src/main/java/ai/duagenai/design/feature/chat/navigation/ChatEntries.kt", "ChatRoute("),
);

claim("1", "AndroidManifest.xml registers DuaGenAIApplication", () =>
  has("app/src/main/AndroidManifest.xml", 'android:name=".DuaGenAIApplication"'),
);

claim("1", "DefaultAppContainer exists in core/di/AppContainer.kt", () =>
  has("app/src/main/java/ai/duagenai/design/core/di/AppContainer.kt", "class DefaultAppContainer"),
);

claim("1", "README.md is a real README, not a one-liner", () => {
  const src = read("README.md");
  const lines = src.replace(/\n$/, "").split("\n").length;
  // A one-line README is the defect this replaced. Require real content: a
  // heading, a build command and a signing section, and more than 20 lines.
  const ok =
    lines > 20 &&
    src.includes("# Dua-Android-UI") &&
    src.includes("./gradlew :app:testDebugUnitTest") &&
    src.includes("## Release signing");
  return {
    ok,
    expected: "README.md has a heading, a build command, a signing section, >20 lines",
    actual: `${lines} lines, heading=${src.includes("# Dua-Android-UI")}, build=${src.includes("./gradlew :app:testDebugUnitTest")}, signing=${src.includes("## Release signing")}`,
  };
});

claim("1", "the documents/M3-design_v01/ archive is gone", () => {
  const n = run("git", ["ls-files", "documents"])
    .split("\n")
    .filter((l) => l.trim()).length;
  return { ok: n === 0, expected: "0 tracked files under documents/", actual: `${n} tracked files` };
});

claim("1", "no gradle/libs.versions.toml", () => absent("gradle/libs.versions.toml"));
claim("1", "no app/schemas/", () => absent("app/schemas"));
claim("1", "no supabase/", () => absent("supabase"));
claim("1", "no webpages/", () => absent("webpages"));
claim("1", ".github/dependabot.yml configures weekly grouped updates for github-actions only", () => {
  if (!exists(".github/dependabot.yml")) {
    return { ok: false, expected: ".github/dependabot.yml present", actual: "missing" };
  }
  const src = read(".github/dependabot.yml");
  const code = src
    .split(/\r?\n/)
    .filter((l) => !/^\s*#/.test(l))
    .join("\n");
  const hasVersion2 = /^\s*version:\s*2\s*$/m.test(code);
  const ecosystems = [...code.matchAll(/^\s*-?\s*package-ecosystem:\s*["']?([^"'\s#]+)["']?/gm)].map((m) => m[1]);
  const onlyGithubActions = ecosystems.length === 1 && ecosystems[0] === "github-actions";
  const hasRootDir = /^\s*directory:\s*["']?\/["']?\s*$/m.test(code);
  const hasWeekly = /^\s*interval:\s*["']?weekly["']?\s*$/m.test(code);
  const hasGroups =
    /^\s*groups:\s*$/m.test(code) &&
    /^\s*patterns:\s*$/m.test(code) &&
    /^\s*-\s*["']?\*["']?\s*$/m.test(code);
  const ok = hasVersion2 && onlyGithubActions && hasRootDir && hasWeekly && hasGroups;
  return {
    ok,
    expected: 'version: 2, package-ecosystem: "github-actions" only, directory: "/", weekly schedule, grouped "*" pattern',
    actual: ok
      ? "present"
      : `version2=${hasVersion2}, ecosystems=[${ecosystems.join(",")}], rootDir=${hasRootDir}, weekly=${hasWeekly}, groups=${hasGroups}`,
  };
});

claim("1", "no Room, no KSP, no KAPT, no MigrationTest", () => {
  const hits = grepLineCount(
    /androidx\.room|\bksp\b|\bkapt\b|MigrationTest/,
    ["."],
    { exts: [".kts", ".kt", ".properties"] },
  );
  return { ok: hits === 0, expected: "0 matches", actual: `${hits} matches` };
});

claim("1", "pr-checks.yml has a pull_request trigger on main", () => {
  const src = read(".github/workflows/pr-checks.yml");
  const ok = /on:\s*\n\s*pull_request:/.test(src) && /branches:\s*\[main\]/.test(src);
  return { ok, expected: "on: pull_request: branches: [main]", actual: ok ? "present" : "missing" };
});

claim("1", "app/lint-baseline.xml exists for the lintDebug step", () =>
  present("app/lint-baseline.xml"),
);
claim("1", ".editorconfig exists with Kotlin and Compose ktlint rules", () => {
  if (!exists(".editorconfig")) {
    return { ok: false, expected: ".editorconfig present", actual: "missing" };
  }
  const src = read(".editorconfig");
  const required = [
    "ktlint_code_style = ktlint_official",
    "max_line_length = 120",
    "ktlint_function_naming_ignore_when_annotated_with = Composable",
  ];
  const missing = required.filter((entry) => !src.includes(entry));
  return {
    ok: missing.length === 0,
    expected: required.join(", "),
    actual: missing.length === 0 ? "all present" : `missing: ${missing.join(", ")}`,
  };
});
claim("1", "ktlint-baseline.xml is removed and .git-blame-ignore-revs exists", () => {
  const baselineAbsent = !exists("ktlint-baseline.xml");
  const blameIgnorePresent = exists(".git-blame-ignore-revs");
  return {
    ok: baselineAbsent && blameIgnorePresent,
    expected: "ktlint-baseline.xml absent, .git-blame-ignore-revs present",
    actual: `baseline=${baselineAbsent ? "absent" : "present"} blameIgnore=${blameIgnorePresent ? "present" : "missing"}`,
  };
});
claim("1", "pr-checks.yml runs standalone checksum-verified ktlint in kotlin-style job", () => {
  const src = read(".github/workflows/pr-checks.yml");
  const start = src.search(/^  kotlin-style:\s*$/m);
  if (start < 0) {
    return { ok: false, expected: "kotlin-style job in pr-checks.yml", actual: "missing" };
  }
  const rest = src.slice(start + 1);
  const nextJob = rest.search(/\n  [a-zA-Z0-9_-]+:\s*\n/);
  const job = nextJob >= 0 ? src.slice(start, start + 1 + nextJob) : src.slice(start);
  const hasGuard = job.includes("github.event.changes.base != null");
  const hasChecksum = /sha256sum\s+-c/.test(job);
  const hasKtlintRun = /ktlint\s+"app\/src\/\*\*\/\*\.kt"\s+"\*\*\/\*\.kts"/.test(job) && !/--baseline/.test(job);
  const noSdkOrGradle = !/setup-android|setup-gradle|gradlew/.test(job);
  const ok = hasGuard && hasChecksum && hasKtlintRun && noSdkOrGradle;
  return {
    ok,
    expected: "base-change guard, sha256sum -c, baseline-free ktlint over app/src/**/*.kt and **/*.kts, no Android SDK or Gradle",
    actual: `guard=${hasGuard} checksum=${hasChecksum} ktlint=${hasKtlintRun} noSdkOrGradle=${noSdkOrGradle}`,
  };
});
claim("1", "pr-checks.yml runs testDebugUnitTest and lintDebug, not assembleDebug", () => {
  // Only the step bodies count, not the header comments. A `run: |` block
  // spans several lines, so everything after the first `run:` is read.
  const src = read(".github/workflows/pr-checks.yml");
  const runBodies = src.slice(src.search(/^\s+run:/m)).split("\n").filter((l) => !/^\s*#/.test(l)).join("\n");
  const runs = /testDebugUnitTest/.test(runBodies);
  const noAssemble = !/assembleDebug/.test(runBodies);
  const lint = /lintDebug/.test(runBodies);
  return {
    ok: runs && noAssemble && lint,
    expected: "testDebugUnitTest yes, assembleDebug no, lintDebug yes",
    actual: `testDebugUnitTest=${runs} assembleDebug=${!noAssemble} lintDebug=${lint}`,
  };
});

claim("6.19", "every hex colour in the root DESIGN.md is a token in Color.kt", () => {
  const color = "app/src/main/java/ai/duagenai/design/core/designsystem/Color.kt";
  if (!exists("DESIGN.md") || !exists(color)) return { ok: false, expected: "DESIGN.md and Color.kt", actual: "missing" };
  const tokens = read(color).split(/\r?\n/).filter((l) => l.startsWith("val ")).join("\n");
  const hexes = [...new Set([...read("DESIGN.md").matchAll(/#([0-9A-F]{6})\b/g)].map((m) => m[1]))];
  const missing = hexes.filter((h) => !new RegExp(`Color\\(0x[0-9A-F]{2}${h}\\)`).test(tokens));
  return {
    ok: hexes.length > 0 && missing.length === 0,
    expected: "all found",
    actual: missing.length ? `not in Color.kt: ${missing.join(", ")}` : `${hexes.length} found`,
  };
});

claim("1", "CONTRIBUTING.md exists at the repo root", () => present("CONTRIBUTING.md"));

claim("1", "CLAUDE.md, .aider.conf.yml and .gemini/settings.json all point at AGENTS.md", () => {
  const files = ["CLAUDE.md", ".aider.conf.yml", ".gemini/settings.json"];
  const missing = files.filter((f) => !exists(f) || !read(f).includes("AGENTS.md"));
  return {
    ok: missing.length === 0,
    expected: "all three mention AGENTS.md",
    actual: missing.length === 0 ? "all three mention it" : `missing in ${missing.join(", ")}`,
  };
});

// ---------------------------------------------------------------------------
// Section 2: Toolchain
// ---------------------------------------------------------------------------

claim("2", "AGP 9.1.1", () => has("build.gradle.kts", 'id("com.android.application") version "9.1.1"'));
claim("2", "Kotlin Compose plugin 2.2.21", () =>
  has("build.gradle.kts", 'id("org.jetbrains.kotlin.plugin.compose") version "2.2.21"'),
);
claim("2", "Gradle wrapper 9.9.3", () =>
  has("gradle/wrapper/gradle-wrapper.properties", "gradle-9.9.3-bin.zip"),
);
claim("2", "compileSdk 37", () => has("app/build.gradle.kts", "compileSdk = 37"));
claim("2", "targetSdk 36", () => has("app/build.gradle.kts", "targetSdk = 36"));
claim("2", "minSdk 24", () => has("app/build.gradle.kts", "minSdk = 24"));
claim("2", "versionCode 2", () => has("app/build.gradle.kts", "versionCode = 2"));
claim("2", 'versionName "1.1"', () => has("app/build.gradle.kts", 'versionName = "1.1"'));
claim("2", "sourceCompatibility 17", () =>
  has("app/build.gradle.kts", "sourceCompatibility = JavaVersion.VERSION_17"),
);
claim("2", "targetCompatibility 17", () =>
  has("app/build.gradle.kts", "targetCompatibility = JavaVersion.VERSION_17"),
);
claim("2", "jvmTarget JVM_17", () => has("app/build.gradle.kts", "JvmTarget.JVM_17"));
claim("2", "the Kotlin Android plugin is not applied", () => {
  const src = read("app/build.gradle.kts");
  const ok = !/org\.jetbrains\.kotlin\.android/.test(src);
  return { ok, expected: "no org.jetbrains.kotlin.android plugin", actual: ok ? "absent" : "applied" };
});
claim("2", "no android.suppressUnsupportedCompileSdk in gradle.properties", () => {
  const ok = !read("gradle.properties").includes("android.suppressUnsupportedCompileSdk");
  return { ok, expected: "absent", actual: ok ? "absent" : "present" };
});
claim("2", "core-ktx 1.19.1", () => has("app/build.gradle.kts", "androidx.core:core-ktx:1.19.1"));
claim("2", "activity-compose 1.13.0", () =>
  has("app/build.gradle.kts", "androidx.activity:activity-compose:1.13.0"),
);
claim("2", "Compose BOM 2026.11.01", () =>
  has("app/build.gradle.kts", "androidx.compose:compose-bom:2026.11.01"),
);
claim("2", "isMinifyEnabled is true", () => has("app/build.gradle.kts", "isMinifyEnabled = true"));
claim("2", "pr-checks.yml runs minifyReleaseWithR8", () => has(".github/workflows/pr-checks.yml", ":app:minifyReleaseWithR8"));
claim("1", "pr-checks.yml also runs when a PR is retargeted to main (edited)", () => {
  const src = read(".github/workflows/pr-checks.yml");
  const ok = /types:\s*\[[^\]]*\bedited\b[^\]]*\]/.test(src) && src.includes("github.event.changes.base != null");
  return { ok, expected: "types include edited, base-change guard", actual: ok ? "present" : "missing" };
});
claim("1", "pr-checks.yml and agents-md-check.yml isolate non-base PR edits in concurrency and job guards", () => {
  const workflows = [
    {
      path: ".github/workflows/pr-checks.yml",
      jobs: ["changes", "unit-tests", "r8-release", "kotlin-style", "pr-checks-gate"],
    },
    {
      path: ".github/workflows/agents-md-check.yml",
      jobs: ["claims", "secret-scan"],
    },
  ];
  const problems = [];
  for (const wf of workflows) {
    const src = read(wf.path);
    const concMatch = src.match(/^concurrency:\r?\n((?:  [^\r\n]+\r?\n?)+)/m);
    const conc = concMatch ? concMatch[1] : "";
    const isolatesEdit =
      conc.includes("github.event.action == 'edited'") &&
      conc.includes("github.event.changes.base == null") &&
      conc.includes("github.run_id") &&
      /cancel-in-progress:\s*true/.test(conc);
    if (!isolatesEdit) {
      problems.push(`${wf.path}: concurrency does not isolate non-base edits`);
    }
    for (const jobName of wf.jobs) {
      const jobRe = new RegExp(`^  ${jobName}:\\r?\\n([\\s\\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\\s\\S]))`, "m");
      const jobMatch = src.match(jobRe);
      const jobBody = jobMatch ? jobMatch[1] : "";
      if (!/^\s+if:[^\r\n]*github\.event\.changes\.base != null/m.test(jobBody)) {
        problems.push(`${wf.path}: job ${jobName} missing base-change if guard`);
      }
    }
  }
  return {
    ok: problems.length === 0,
    expected: "both workflows isolate non-base edited runs in concurrency and guard all jobs with github.event.changes.base != null",
    actual: problems.length === 0 ? "all present" : problems.join("; "),
  };
});
// GitHub counts a skipped required check as passed, so a required job may carry its
// required name only when it really runs, never on a title or description edit.
function hasRequiredJobName(src, name) {
  return src.includes(
    `    name: \${{ (github.event.action != 'edited' || github.event.changes.base != null) && '${name}' || '${name} (title edit)' }}`,
  );
}
claim("1", "a title edit never reports a skipped check under a required name", () => {
  const prChecks = read(".github/workflows/pr-checks.yml");
  const agentsCheck = read(".github/workflows/agents-md-check.yml");
  const missing = [
    [prChecks, "PR checks gate"],
    [agentsCheck, "AGENTS.md claims"],
    [agentsCheck, "Secret scan"],
  ].filter(([src, name]) => !hasRequiredJobName(src, name)).map(([, name]) => name);
  return {
    ok: missing.length === 0,
    expected: "the 3 required jobs use another name on a title or description edit",
    actual: missing.length === 0 ? "holds" : `plain name: ${missing.join(", ")}`,
  };
});
claim("3", "debug-apk-release.yml tries to publish up to 3 times and removes only its own draft", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const ok = src.includes("for attempt in 1 2 3; do") && src.includes("timeout 180 gh release create")
    && /if \[ "\$is_draft" = "true" \]; then\s+gh release delete "\$TAG" --yes/.test(src)
    && src.includes('if [ "$published" != "true" ]; then');
  return { ok, expected: "3 bounded attempts, draft-only delete, and a failure at the end", actual: ok ? "present" : "missing" };
});
claim("1", "pr-checks.yml omits paths-ignore and defines PR checks gate", () => {
  const src = read(".github/workflows/pr-checks.yml");
  const code = src.split("\n").filter((l) => !/^\s*#/.test(l)).join("\n");
  const noPathsIgnore = !/^\s*paths-ignore:/m.test(code);
  const hasFilter = /^\s*changes:\s*$/m.test(code) && code.includes("run_gradle");
  const hasGate = hasRequiredJobName(code, "PR checks gate");
  return {
    ok: noPathsIgnore && hasFilter && hasGate,
    expected: "no paths-ignore, changes path-filter job, and PR checks gate job",
    actual: `noPathsIgnore=${noPathsIgnore} hasFilter=${hasFilter} hasGate=${hasGate}`,
  };
});
claim("2", "CI installs platforms;android-37.0", () => {
  const files = [".github/workflows/debug-apk-release.yml", ".github/workflows/pr-checks.yml"];
  const bad = files.filter((f) => !read(f).includes('"platforms;android-37.0"'));
  return { ok: bad.length === 0, expected: "android-37.0 in both", actual: bad.length ? bad.join(", ") : "ok" };
});
claim("2", "a release signingConfig is declared", () => {
  const src = read("app/build.gradle.kts");
  const ok = /signingConfigs\s*\{/.test(src) && /create\("release"\)/.test(src);
  return { ok, expected: "signingConfigs block creating a release config", actual: ok ? "present" : "missing" };
});
claim("2", "checkReleaseSigning gates assembleRelease and bundleRelease", () => {
  const src = read("app/build.gradle.kts");
  const ok =
    src.includes('tasks.register("checkReleaseSigning")') &&
    /assembleRelease/.test(src) &&
    /bundleRelease/.test(src);
  return { ok, expected: "checkReleaseSigning registered and wired to both release tasks", actual: ok ? "present" : "missing" };
});
claim("2", "the release signing key is never read from a committed file", () => {
  const src = read("app/build.gradle.kts");
  const ok = src.includes("keystore.properties") && src.includes("DUA_KEYSTORE_PATH");
  return { ok, expected: "reads keystore.properties or DUA_KEYSTORE_PATH", actual: ok ? "present" : "missing" };
});
claim("2", "gradle.properties sets -Xmx2048m", () => has("gradle.properties", "org.gradle.jvmargs=-Xmx2048m"));
claim("2", "kotlin daemon heap is -Xmx1024m", () =>
  has("gradle.properties", "kotlin.daemon.jvmargs=-Xmx1024m"),
);
claim("2", "configuration cache is on", () => has("gradle.properties", "org.gradle.configuration-cache=true"));
claim("2", "parallel build is on", () => has("gradle.properties", "org.gradle.parallel=true"));
claim("2", "build cache is on", () => has("gradle.properties", "org.gradle.caching=true"));

// ---------------------------------------------------------------------------
// Section 3: Commands and CI
// ---------------------------------------------------------------------------

claim("3", 'debug-apk-release.yml is named "Debug APK Release"', () =>
  has(".github/workflows/debug-apk-release.yml", "name: Debug APK Release"),
);
claim("3", "debug-apk-release.yml sets workflow-level permissions to contents: read only", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const match = src.match(/^permissions:\r?\n((?:  [^\r\n]+\r?\n?)+)/m);
  const perms = match
    ? match[1]
        .split(/\r?\n/)
        .map((l) => l.trim())
        .filter((l) => l && !l.startsWith("#"))
    : [];
  const ok = perms.length === 1 && perms[0] === "contents: read";
  return {
    ok,
    expected: "workflow-level permissions: contents: read only",
    actual: perms.length ? perms.join(", ") : "missing",
  };
});
claim("3", "debug-apk-release.yml splits read-only test job from build-and-publish job", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const testMatch = src.match(/^  test:\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const publishMatch = src.match(/^  build-and-publish:\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const testJob = testMatch ? testMatch[1] : "";
  const publishJob = publishMatch ? publishMatch[1] : "";
  const testOk =
    testJob.includes("contents: read") &&
    testJob.includes("pull-requests: read") &&
    testJob.includes("merge_commit_sha") &&
    testJob.includes(":app:testDebugUnitTest") &&
    !testJob.includes("DUA_DEBUG_KEYSTORE_B64") &&
    !testJob.includes("contents: write");
  const publishOk =
    /^\s+needs:\s*test\b/m.test(publishJob) &&
    publishJob.includes("contents: write") &&
    publishJob.includes("secrets.DUA_DEBUG_KEYSTORE_B64") &&
    publishJob.includes(":app:assembleDebug") &&
    publishJob.includes(":app:assemblePerf") &&
    publishJob.includes("gh release create");
  const noArtifacts = !/^\s*-?\s*uses:\s*actions\/(?:upload|download)-artifact/m.test(src);
  const ok = testOk && publishOk && noArtifacts;
  return {
    ok,
    expected: "read-only test job gating build-and-publish job with zero upload/download-artifact",
    actual: ok
      ? "present"
      : `testOk=${testOk}, publishOk=${publishOk}, noArtifacts=${noArtifacts}`,
  };
});
claim("3", "all three workflows and .github/actions pin every external uses: action to a 40-char commit SHA", () => {
  const files = [
    ".github/workflows/pr-checks.yml",
    ".github/workflows/agents-md-check.yml",
    ".github/workflows/debug-apk-release.yml",
    ...walkFiles(".github/actions", { exts: [".yml", ".yaml"] }),
  ];
  const externalUses = [];
  const invalidLocal = [];
  for (const file of files) {
    const usesLines = read(file)
      .split(/\r?\n/)
      .map((l) => l.trim())
      .filter((l) => /^-?\s*uses:\s*/.test(l));
    if (usesLines.length === 0) {
      invalidLocal.push(`${file}: no uses: lines found`);
      continue;
    }
    for (const line of usesLines) {
      const localMatch = line.match(/^-?\s*uses:\s*(\.\/\.github\/actions\/[^\s#]+)/);
      if (localMatch) {
        const localDir = localMatch[1].replace(/^\.\//, "");
        if (!exists(`${localDir}/action.yml`) && !exists(`${localDir}/action.yaml`)) {
          invalidLocal.push(`${file}: ${line}`);
        }
        continue;
      }
      externalUses.push({ file, line });
    }
  }
  const unpinned = externalUses.filter(({ line }) => !/@[0-9a-f]{40}\b/.test(line));
  return {
    ok: externalUses.length > 0 && unpinned.length === 0 && invalidLocal.length === 0,
    expected: "all external uses: lines across all three workflows and .github/actions pinned to a 40-char commit SHA and local ./.github/actions/ paths valid",
    actual:
      unpinned.length || invalidLocal.length
        ? [...unpinned.map((u) => `${u.file}: ${u.line}`), ...invalidLocal].join("; ")
        : `${externalUses.length} external pinned across ${files.length} files`,
  };
});
claim("3", "pr-checks.yml and debug-apk-release.yml share .github/actions/setup-android-gradle and use --max-workers=2 with CI heap limits", () => {
  const actionPath = ".github/actions/setup-android-gradle/action.yml";
  const hasAction = exists(actionPath);
  const files = [".github/workflows/pr-checks.yml", ".github/workflows/debug-apk-release.yml"];
  const usesSharedAction = files.every((f) => read(f).includes("uses: ./.github/actions/setup-android-gradle"));
  const gradleLines = files.flatMap((f) =>
    read(f)
      .split(/\r?\n/)
      .map((l) => l.trim())
      .filter((l) => l.includes("./gradlew ")),
  );
  const validGradleLines =
    gradleLines.length === 4 &&
    gradleLines.every(
      (l) =>
        l.includes("--max-workers=2") &&
        l.includes('-Dorg.gradle.jvmargs="-Xmx3072m -XX:+UseParallelGC -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"') &&
        l.includes('-Pkotlin.daemon.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"'),
    );
  const ok = hasAction && usesSharedAction && validGradleLines;
  return {
    ok,
    expected: "shared setup-android-gradle action and 4 CI Gradle invocations with --max-workers=2 and bounded CI heap flags",
    actual: ok
      ? "present"
      : `hasAction=${hasAction}, usesSharedAction=${usesSharedAction}, gradleLines=${gradleLines.length}, validGradleLines=${validGradleLines}`,
  };
});
claim("3", "debug-apk-release.yml runs testDebugUnitTest and assembleDebug", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const ok = /testDebugUnitTest/.test(src) && /assembleDebug/.test(src);
  return { ok, expected: "both tasks present", actual: ok ? "both present" : "one missing" };
});
claim("3", "debug-apk-release.yml skips repeated unit tests only for identical code that a PR already tested", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const testMatch = src.match(/^  test:\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const testJob = testMatch ? testMatch[1] : "";
  const required = {
    pushOnly: "if: github.event_name == 'push'",
    sameTree: '"$merge_tree" != "$head_tree"',
    upToDate: ".behind_by == 0",
    noWorkflowChange: 'startswith(".github/") | not',
    actionsOnly: '.app.slug == "github-actions"',
    unitTestsGreen: 'any(. == "success") and all(. == "success" or . == "skipped")',
    checksRead: "checks: read",
  };
  const missing = Object.entries(required)
    .filter(([, text]) => !testJob.includes(text))
    .map(([name]) => name);
  const runStep = /- name: Run unit tests\r?\n\s+if: steps\.reuse\.outputs\.tested != 'true'\r?\n\s+run: \.\/gradlew :app:testDebugUnitTest/.test(testJob);
  const ok = missing.length === 0 && runStep;
  return {
    ok,
    expected: "every reuse condition present, and unit tests run unless the reuse step reports tested=true",
    actual: ok ? "present" : `missing=[${missing.join(", ")}] runStep=${runStep}`,
  };
});
claim("3", "pr-checks.yml unit-tests restores the Gradle cache of the release test job", () => {
  const src = read(".github/workflows/pr-checks.yml");
  const match = src.match(/^  unit-tests:\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const ok = Boolean(match && /^      GRADLE_BUILD_ACTION_CACHE_KEY_JOB: test$/m.test(match[1]));
  return { ok, expected: "GRADLE_BUILD_ACTION_CACHE_KEY_JOB: test on unit-tests", actual: ok ? "present" : "missing" };
});
claim("1", "pr-checks.yml skips Gradle and ktlint only for the listed non-app paths", () => {
  const src = read(".github/workflows/pr-checks.yml");
  const ok =
    src.includes('*.kt|*.kts) run_gradle="true" ;;') &&
    src.includes(
      "*.md|docs/*|scripts/*|.githooks/*|.git-blame-ignore-revs|.gitleaks.toml|.github/workflows/agents-md-check.yml|.github/workflows/debug-apk-release.yml) ;;",
    ) &&
    src.includes('*) run_gradle="true" ;;');
  return { ok, expected: "the exact skip list, with every other file running the checks", actual: ok ? "present" : "changed" };
});
claim("3", "debug-apk-release.yml runs on push to main and on workflow_dispatch", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const ok = /push:/.test(src) && /branches:\s*\[main\]/.test(src) && /workflow_dispatch:/.test(src);
  return { ok, expected: "push to main plus workflow_dispatch", actual: ok ? "present" : "missing" };
});
claim("3", "debug-apk-release.yml ignores non-app paths on push while keeping workflow_dispatch unfiltered", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const pushMatch = src.match(/^  push:\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|^[a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const pushBlock = pushMatch ? pushMatch[1] : "";
  const dispatchMatch = src.match(/^  workflow_dispatch:\s*([^\r\n]*)\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|^[a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const dispatchBody = dispatchMatch ? dispatchMatch[2] : "";
  const requiredIgnored = [
    "**/*.md",
    "docs/**",
    "scripts/**",
    ".githooks/**",
    ".editorconfig",
    ".git-blame-ignore-revs",
    ".gitleaks.toml",
    ".github/workflows/pr-checks.yml",
    ".github/workflows/agents-md-check.yml",
  ];
  const pathsIgnoreMatch = pushBlock.match(/^    paths-ignore:\r?\n((?:      -\s*[^\r\n]+\r?\n?)+)/m);
  const ignored = pathsIgnoreMatch
    ? pathsIgnoreMatch[1]
        .split(/\r?\n/)
        .map((l) => l.trim().replace(/^-\s*/, "").replace(/^["']|["']$/g, ""))
        .filter(Boolean)
    : [];
  const missing = requiredIgnored.filter((p) => !ignored.includes(p));
  const dispatchUnfiltered = Boolean(dispatchMatch) && !/paths(?:-ignore)?:/.test(dispatchBody);
  const ok = missing.length === 0 && dispatchUnfiltered;
  return {
    ok,
    expected: "all 9 non-app paths in on.push.paths-ignore and unfiltered workflow_dispatch",
    actual: ok ? `${ignored.length} ignored paths, unfiltered workflow_dispatch` : `missing=[${missing.join(", ")}] dispatchUnfiltered=${dispatchUnfiltered}`,
  };
});
claim("3", "debug-apk-release.yml uses job-level concurrency to cancel superseded tests without interrupting publish", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const noWorkflowConcurrency = !/^concurrency:/m.test(src);
  const testMatch = src.match(/^  test:\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const publishMatch = src.match(/^  build-and-publish:\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const testJob = testMatch ? testMatch[1] : "";
  const publishJob = publishMatch ? publishMatch[1] : "";
  const testOk =
    /^\s+concurrency:\r?\n[\s\S]*?^\s+group:\s*debug-apk-release-test-\$\{\{\s*github\.ref\s*\}\}/m.test(testJob) &&
    /^\s+cancel-in-progress:\s*true\b/m.test(testJob);
  const publishOk =
    /^\s+concurrency:\r?\n[\s\S]*?^\s+group:\s*debug-apk-release-publish-\$\{\{\s*github\.ref\s*\}\}/m.test(publishJob) &&
    /^\s+cancel-in-progress:\s*false\b/m.test(publishJob);
  const ok = noWorkflowConcurrency && testOk && publishOk;
  return {
    ok,
    expected: "no workflow-level concurrency; test cancels in-progress; build-and-publish does not",
    actual: ok ? "present" : `noWorkflowConcurrency=${noWorkflowConcurrency} testOk=${testOk} publishOk=${publishOk}`,
  };
});
claim("4", "the CI debug APK is signed with the fixed keystore from DUA_DEBUG_KEYSTORE_B64", () => {
  const wf = read(".github/workflows/debug-apk-release.yml");
  const gradle = read("app/build.gradle.kts");
  const ok = wf.includes("secrets.DUA_DEBUG_KEYSTORE_B64") && wf.includes("DUA_DEBUG_KEYSTORE_PATH") && gradle.includes("DUA_DEBUG_KEYSTORE_PATH");
  return { ok, expected: "secret restored in the workflow and read by the debug signing config", actual: ok ? "present" : "missing" };
});
claim("6.4", "debug-apk-release.yml publishes only commits merged through a PR", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const ok = src.includes("merge_commit_sha") && src.includes("pull-requests: read");
  return { ok, expected: "release guard step and pull-requests: read", actual: ok ? "present" : "missing" };
});
claim("3", "debug-apk-release.yml scopes contents: write to build-and-publish", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const publishMatch = src.match(/^  build-and-publish:\r?\n([\s\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\s\S]))/m);
  const ok = Boolean(publishMatch && publishMatch[1].includes("contents: write"));
  return { ok, expected: "contents: write in build-and-publish job", actual: ok ? "present" : "missing" };
});
claim("3", "debug-apk-release.yml has id-token: write and attestations: write", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const ok = src.includes("id-token: write") && src.includes("attestations: write");
  return { ok, expected: "id-token: write and attestations: write", actual: ok ? "present" : "missing" };
});
claim("3", "debug-apk-release.yml publishes SHA256SUMS.txt and attests build provenance", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const ok =
    src.includes("SHA256SUMS.txt") &&
    src.includes("actions/attest-build-provenance") &&
    src.includes("subject-checksums: SHA256SUMS.txt");
  return {
    ok,
    expected: "SHA256SUMS.txt and actions/attest-build-provenance with subject-checksums",
    actual: ok ? "present" : "missing",
  };
});
claim("3", "debug-apk-release.yml verifies, hashes, attests, and publishes the perf R8 mapping file", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const hasMappingPath = src.includes("app/build/outputs/mapping/perf/mapping.txt");
  const checksNonEmpty = /\[ ! -f "\$PERF_MAPPING" \] \|\| \[ ! -s "\$PERF_MAPPING" \]/.test(src);
  const hasAssetName = src.includes("dua-perf-${SHORT_SHA}-mapping.txt");
  const checksumMatch = src.match(/sha256sum\s+"\$ASSET"\s+"\$PERF_ASSET"\s+"\$PERF_MAPPING_ASSET"\s*>\s*SHA256SUMS\.txt/);
  const attestMatch = src.match(/uses:\s*actions\/attest-build-provenance@[0-9a-f]{40}\b/);
  const releaseMatch = src.match(/gh release create "\$TAG" "\$ASSET" "\$PERF_ASSET" "\$PERF_MAPPING_ASSET" SHA256SUMS\.txt/);
  const inChecksumsBeforeAttest = Boolean(checksumMatch && attestMatch && checksumMatch.index < attestMatch.index);
  const inReleaseAfterAttest = Boolean(releaseMatch && attestMatch && attestMatch.index < releaseMatch.index);
  const inNotes =
    src.includes("Perf R8 mapping size") &&
    src.includes("Perf R8 mapping SHA-256") &&
    src.includes("retrace ${PERF_MAPPING_ASSET}");
  const ok =
    hasMappingPath &&
    checksNonEmpty &&
    hasAssetName &&
    inChecksumsBeforeAttest &&
    inReleaseAfterAttest &&
    inNotes;
  return {
    ok,
    expected:
      "perf mapping.txt verified non-empty, copied to dua-perf-<sha>-mapping.txt, hashed before provenance attestation, uploaded in gh release create, and documented with retrace in release notes",
    actual: ok
      ? "present"
      : `hasMappingPath=${hasMappingPath}, checksNonEmpty=${checksNonEmpty}, hasAssetName=${hasAssetName}, inChecksumsBeforeAttest=${inChecksumsBeforeAttest}, inReleaseAfterAttest=${inReleaseAfterAttest}, inNotes=${inNotes}`,
  };
});
claim("3", "debug-apk-release.yml never runs lintDebug, assembleRelease or connectedDebugAndroidTest", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const bad = ["lintDebug", "assembleRelease", "connectedDebugAndroidTest"].filter((t) => src.includes(t));
  return { ok: bad.length === 0, expected: "none of the three", actual: bad.length ? bad.join(", ") : "none" };
});
claim("3", "pr-checks.yml has contents: read", () => has(".github/workflows/pr-checks.yml", "contents: read"));
claim("3", "SDK package install failure is not swallowed", () => {
  const files = [
    ".github/workflows/debug-apk-release.yml",
    ".github/workflows/pr-checks.yml",
    ...walkFiles(".github/actions", { exts: [".yml", ".yaml"] }),
  ];
  const bad = files.filter((f) =>
    read(f)
      .split(/\r?\n/)
      .some((line) => /\bsdkmanager\b/.test(line) && !line.includes("--licenses") && /\|\|\s*true\b/.test(line)),
  );
  return {
    ok: bad.length === 0,
    expected: "neither workflows nor .github/actions swallow SDK package installs",
    actual: bad.length ? bad.join(", ") : "clean",
  };
});
claim("3", "pr-checks.yml and debug-apk-release.yml run SHA-pinned gradle/actions/wrapper-validation before gradlew", () => {
  const extractJob = (src, jobName) => {
    const match = src.match(new RegExp(`^  ${jobName}:\\r?\\n([\\s\\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\\s\\S]))`, "m"));
    return match ? match[1] : "";
  };
  const pinnedRe = /uses:\s*gradle\/actions\/wrapper-validation@[0-9a-f]{40}\b/;
  const hasPinnedBefore = (job, marker) => {
    const valIdx = job.search(pinnedRe);
    const markerIdx = job.indexOf(marker);
    return valIdx >= 0 && markerIdx >= 0 && valIdx < markerIdx;
  };
  const prSrc = read(".github/workflows/pr-checks.yml");
  const relSrc = read(".github/workflows/debug-apk-release.yml");
  const checks = {
    "pr-checks.unit-tests": hasPinnedBefore(extractJob(prSrc, "unit-tests"), "./gradlew"),
    "pr-checks.r8-release": hasPinnedBefore(extractJob(prSrc, "r8-release"), "./gradlew"),
    "release.test": hasPinnedBefore(extractJob(relSrc, "test"), "./gradlew"),
    "release.build-and-publish.keystore": hasPinnedBefore(
      extractJob(relSrc, "build-and-publish"),
      "DUA_DEBUG_KEYSTORE_B64",
    ),
    "release.build-and-publish.gradlew": hasPinnedBefore(extractJob(relSrc, "build-and-publish"), "./gradlew"),
  };
  const failed = Object.entries(checks)
    .filter(([, ok]) => !ok)
    .map(([name]) => name);
  return {
    ok: failed.length === 0,
    expected: "SHA-pinned gradle/actions/wrapper-validation before ./gradlew in all Gradle jobs (and before keystore restore)",
    actual: failed.length ? `failed: ${failed.join(", ")}` : "all Gradle jobs validated",
  };
});
claim("3", "setup-android-gradle action configures SHA-pinned setup-gradle with high-churn cache exclusion defaults and cache inputs", () => {
  const actionPath = ".github/actions/setup-android-gradle/action.yml";
  if (!exists(actionPath)) {
    return { ok: false, expected: `${actionPath} present`, actual: "missing" };
  }
  const src = read(actionPath)
    .split(/\r?\n/)
    .filter((l) => !/^\s*#/.test(l))
    .join("\n");
  const requiredExcludes = ["caches/build-cache-1", "caches/*/transforms", "caches/transforms-*"];
  const hasSetupGradle = /uses:\s*gradle\/actions\/setup-gradle@[0-9a-f]{40}\b/.test(src);
  const forwardsReadOnly = /^\s+cache-read-only:\s*\$\{\{\s*inputs\.cache-read-only\s*\}\}\s*$/m.test(src);
  const forwardsCleanup = /^\s+cache-cleanup:\s*\$\{\{\s*inputs\.cache-cleanup\s*\}\}\s*$/m.test(src);
  const forwardsExcludes = /^\s+gradle-home-cache-excludes:\s*\$\{\{\s*inputs\.gradle-home-cache-excludes\s*\}\}\s*$/m.test(src);
  const missingExcludes = requiredExcludes.filter((p) => !src.includes(p));
  const ok = hasSetupGradle && forwardsReadOnly && forwardsCleanup && forwardsExcludes && missingExcludes.length === 0;
  return {
    ok,
    expected: "SHA-pinned setup-gradle forwarding cache-read-only, cache-cleanup, and default high-churn gradle-home-cache-excludes",
    actual: ok
      ? "configured"
      : `setupGradle=${hasSetupGradle}, readOnly=${forwardsReadOnly}, cleanup=${forwardsCleanup}, excludes=${forwardsExcludes}, missing=${missingExcludes.join("|") || "none"}`,
  };
});
claim("3", "pr-checks.yml configures setup-android-gradle with cache-read-only: true", () => {
  const src = read(".github/workflows/pr-checks.yml");
  const jobs = ["unit-tests", "r8-release"];
  const failures = [];
  for (const jobName of jobs) {
    const m = src.match(new RegExp(`^  ${jobName}:\\r?\\n([\\s\\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\\s\\S]))`, "m"));
    const body = m
      ? m[1]
          .split(/\r?\n/)
          .filter((l) => !/^\s*#/.test(l))
          .join("\n")
      : "";
    const usesSharedAction = /uses:\s*\.\/\.github\/actions\/setup-android-gradle\b/.test(body);
    const hasReadOnly = /^\s+cache-read-only:\s*true\s*$/m.test(body);
    const clearsExcludes = /^\s+gradle-home-cache-excludes:\s*(?:""|''|)\s*$/m.test(body);
    if (!usesSharedAction || !hasReadOnly || clearsExcludes) {
      failures.push(
        `${jobName}(sharedAction=${usesSharedAction}, readOnly=${hasReadOnly}, clearsExcludes=${clearsExcludes})`,
      );
    }
  }
  return {
    ok: failures.length === 0,
    expected: "unit-tests and r8-release use ./.github/actions/setup-android-gradle with cache-read-only: true",
    actual: failures.length ? failures.join("; ") : "both configured",
  };
});
claim("3", "debug-apk-release.yml configures setup-android-gradle with cache-cleanup: on-success", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const jobs = ["test", "build-and-publish"];
  const failures = [];
  for (const jobName of jobs) {
    const m = src.match(new RegExp(`^  ${jobName}:\\r?\\n([\\s\\S]*?)(?=^  [a-zA-Z0-9_-]+:|(?![\\s\\S]))`, "m"));
    const body = m
      ? m[1]
          .split(/\r?\n/)
          .filter((l) => !/^\s*#/.test(l))
          .join("\n")
      : "";
    const usesSharedAction = /uses:\s*\.\/\.github\/actions\/setup-android-gradle\b/.test(body);
    const hasCleanup = /^\s+cache-cleanup:\s*on-success\s*$/m.test(body);
    const clearsExcludes = /^\s+gradle-home-cache-excludes:\s*(?:""|''|)\s*$/m.test(body);
    if (!usesSharedAction || !hasCleanup || clearsExcludes) {
      failures.push(
        `${jobName}(sharedAction=${usesSharedAction}, cleanup=${hasCleanup}, clearsExcludes=${clearsExcludes})`,
      );
    }
  }
  return {
    ok: failures.length === 0,
    expected: "test and build-and-publish use ./.github/actions/setup-android-gradle with cache-cleanup: on-success",
    actual: failures.length ? failures.join("; ") : "both configured",
  };
});
claim("3", "docs/BUILD.md documents the CI Gradle cache exclusion and lifecycle policy", () => {
  const doc = read("docs/BUILD.md");
  const needed = [
    ".github/actions/setup-android-gradle/action.yml",
    "gradle-home-cache-excludes",
    "caches/build-cache-1",
    "caches/*/transforms",
    "caches/transforms-*",
    "cache-read-only: true",
    "cache-cleanup: on-success",
  ];
  const missing = needed.filter((token) => !doc.includes(token));
  return {
    ok: missing.length === 0,
    expected: "all Gradle cache exclusion and lifecycle settings documented in docs/BUILD.md",
    actual: missing.length ? `missing ${missing.join(", ")}` : "all documented",
  };
});
claim("4", "debug-apk-release.yml fails fast when DUA_DEBUG_KEYSTORE_B64 is missing or decodes empty", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const stepMatch = src.match(/- name: Restore the fixed debug signing key[\s\S]*?(?=\n\s+- name:|\n\s+# |\n\w|$)/);
  const step = stepMatch ? stepMatch[0] : "";
  const noWarningFallback = !step.includes("::warning::") && !/\bexit\s+0\b/.test(step);
  const failsOnMissing = /\[ -z "\$\{DEBUG_KEYSTORE_B64\}" \]/.test(step) && step.includes("::error::") && /\bexit\s+1\b/.test(step);
  const checksNonEmpty = /\[ ! -s "\$\{KEYSTORE\}" \]/.test(step);
  const ok = Boolean(step) && noWarningFallback && failsOnMissing && checksNonEmpty;
  return {
    ok,
    expected: "fail-fast error + exit 1 on missing secret and non-empty decoded keystore check",
    actual: ok
      ? "enforced"
      : `step=${Boolean(step)} noWarningFallback=${noWarningFallback} failsOnMissing=${failsOnMissing} checksNonEmpty=${checksNonEmpty}`,
  };
});
claim("4", "debug-apk-release.yml enforces strict apksigner verify and matching signing certificates", () => {
  const src = read(".github/workflows/debug-apk-release.yml");
  const checksExecutable = /\[ ! -x "\$\{APKSIGNER\}" \]/.test(src);
  const verifyLines = src
    .split(/\r?\n/)
    .filter((l) => /apksigner["']?\s+verify\b/i.test(l) || /\$\{APKSIGNER\}["']?\s+verify\b/.test(l));
  const noMaskedVerify = verifyLines.length >= 2 && verifyLines.every((l) => !l.includes("|| true"));
  const noUnknownFallback = !src.includes("CERT_SHA256:-unknown") && !src.includes("PERF_CERT_SHA256:-unknown");
  const validatesHex = /\^\[0-9a-fA-F\]\{64\}\$/.test(src);
  const comparesCerts = src.includes("${CERT_SHA256,,}") && src.includes("${PERF_CERT_SHA256,,}");
  const ok = checksExecutable && noMaskedVerify && noUnknownFallback && validatesHex && comparesCerts;
  return {
    ok,
    expected: "executable apksigner check, unmasked verify calls, no unknown fallback, 64-hex validation, and cert comparison",
    actual: ok
      ? "enforced"
      : `checksExecutable=${checksExecutable} noMaskedVerify=${noMaskedVerify} noUnknownFallback=${noUnknownFallback} validatesHex=${validatesHex} comparesCerts=${comparesCerts}`,
  };
});

// ---------------------------------------------------------------------------
// Section 4: What must never be committed
// ---------------------------------------------------------------------------

claim("4", ".gitignore blocks the listed build and secret paths", () => {
  const src = read(".gitignore");
  const needed = [".gradle/", "build/", "local.properties", "*.jks", "*.keystore", ".env", "node_modules/"];
  const missing = needed.filter((p) => !src.includes(p));
  return {
    ok: missing.length === 0,
    expected: "all listed patterns present",
    actual: missing.length ? `missing ${missing.join(", ")}` : "all present",
  };
});

claim("4", "no keystore, .env or signing file anywhere in git history", () => {
  // Every path ever added anywhere in history, deduplicated, then counted
  // against the secret-file pattern. This replaces
  // `git log ... | sort -u | grep -icE ...`, whose real pipes were the other
  // half of the Windows problem: cmd.exe would have run them, but the quoted
  // alternation inside the pattern would still have been mangled.
  const added = run("git", [
    "log",
    "--all",
    "--pretty=format:",
    "--name-only",
    "--diff-filter=A",
  ]);
  const unique = [...new Set(added.split("\n").map((l) => l.trim()).filter(Boolean))];
  const secret = /keystore|\.jks|\.keystore|\.env$|\.env\.|signing|\.p12|\.pem/i;
  const count = unique.filter((p) => secret.test(p)).length;
  return { ok: count === 0, expected: "0", actual: String(count) };
});

claim("4", "agents-md-check.yml runs a SHA-pinned secret-scan job with contents: read and fetch-depth: 0", () => {
  const src = read(".github/workflows/agents-md-check.yml");
  const hasJob = /^\s{2}secret-scan:/m.test(src);
  const hasReadPerms = /permissions:\s*\n\s+contents:\s*read/.test(src);
  const hasCheckoutSha = /uses:\s*actions\/checkout@[0-9a-f]{40}\b/.test(src);
  const hasFetchDepthZero = /fetch-depth:\s*0\b/.test(src);
  const hasGitleaksSha = /uses:\s*gitleaks\/gitleaks-action@[0-9a-f]{40}\b/.test(src);
  const noPathsIgnore = !/paths-ignore:/.test(src);
  const ok = hasJob && hasReadPerms && hasCheckoutSha && hasFetchDepthZero && hasGitleaksSha && noPathsIgnore;
  return {
    ok,
    expected: "secret-scan job with contents: read, SHA-pinned checkout (fetch-depth: 0) and gitleaks-action, no paths-ignore",
    actual: ok
      ? "present"
      : `job=${hasJob} readPerms=${hasReadPerms} checkoutSha=${hasCheckoutSha} fetchDepth0=${hasFetchDepthZero} gitleaksSha=${hasGitleaksSha} noPathsIgnore=${noPathsIgnore}`,
  };
});

claim("4", ".gitleaks.toml exists and extends the default ruleset", () => {
  if (!exists(".gitleaks.toml")) return { ok: false, expected: ".gitleaks.toml present", actual: "missing" };
  const src = read(".gitleaks.toml");
  const ok = /\[extend\]/.test(src) && /useDefault\s*=\s*true/.test(src);
  return { ok, expected: "[extend] with useDefault = true", actual: ok ? "present" : "missing extend/useDefault" };
});

claim("4", ".githooks/pre-commit exists and never invokes ./gradlew", () => {
  if (!exists(".githooks/pre-commit")) return { ok: false, expected: ".githooks/pre-commit present", actual: "missing" };
  const src = read(".githooks/pre-commit");
  const runsCheck = src.includes("node scripts/check-agents-md.mjs");
  const runsKtlint =
    src.includes("git diff --cached --name-only --diff-filter=ACMR") &&
    src.includes('ktlint "$@"') &&
    !src.includes("--baseline") &&
    src.includes("*.kt") &&
    src.includes("*.kts");
  const runsGitleaks = src.includes("gitleaks protect --staged --redact");
  const noGradlew = !src.includes("./gradlew");
  const ok = runsCheck && runsKtlint && runsGitleaks && noGradlew;
  return {
    ok,
    expected:
      "runs check-agents-md.mjs, staged baseline-free ktlint (.kt/.kts), and gitleaks protect --staged --redact, without ./gradlew",
    actual: ok
      ? "holds"
      : `check=${runsCheck} ktlint=${runsKtlint} gitleaks=${runsGitleaks} noGradlew=${noGradlew}`,
  };
});

claim("3", "AGENTS.md documents standalone ktlint, .githooks, Secret scan, Kotlin style, and PR checks gate", () => {
  const agents = read("AGENTS.md");
  const prChecks = read(".github/workflows/pr-checks.yml");
  const agentsCheck = read(".github/workflows/agents-md-check.yml");
  const preCommit = read(".githooks/pre-commit");

  const ktlintCmd = 'ktlint "app/src/**/*.kt" "**/*.kts"';
  const hooksCmd = "git config core.hooksPath .githooks";

  const requiredInRepo = [
    ["pr-checks.yml ktlint command", prChecks.includes(ktlintCmd)],
    ["pr-checks.yml Kotlin style job", /^\s+name:\s*Kotlin style\s*$/m.test(prChecks)],
    ["pr-checks.yml PR checks gate job", hasRequiredJobName(prChecks, "PR checks gate")],
    ["agents-md-check.yml Secret scan job", hasRequiredJobName(agentsCheck, "Secret scan")],
    [".githooks/pre-commit opt-in command", preCommit.includes(hooksCmd)],
  ];
  const repoMissing = requiredInRepo.filter(([, present]) => !present).map(([label]) => label);

  const requiredInAgents = [
    ktlintCmd,
    hooksCmd,
    ".githooks",
    "Secret scan",
    "Kotlin style",
    "PR checks gate",
  ];
  const docMissing = requiredInAgents.filter((needle) => !agents.includes(needle));

  const safeSectionMatch = agents.match(/## 3\. Commands[\s\S]*?```bash\r?\n([\s\S]*?)```/);
  const safeHasGradlew = Boolean(safeSectionMatch && safeSectionMatch[1].includes("./gradlew"));

  const ok = repoMissing.length === 0 && docMissing.length === 0 && !safeHasGradlew;
  return {
    ok,
    expected: "AGENTS.md documents ktlint, .githooks, Secret scan, Kotlin style, and PR checks gate in sync with CI and without ./gradlew in safe commands",
    actual: ok
      ? "holds"
      : [
          repoMissing.length ? `repo missing: ${repoMissing.join(", ")}` : "",
          docMissing.length ? `AGENTS.md missing: ${docMissing.join(", ")}` : "",
          safeHasGradlew ? "safe commands block contains ./gradlew" : "",
        ]
          .filter(Boolean)
          .join("; "),
  };
});

claim("3", "README.md CI summary matches workflow jobs and release outputs without stale Markdown-only skip claim", () => {
  const readme = read("README.md");
  const prChecks = read(".github/workflows/pr-checks.yml");
  const agentsCheck = read(".github/workflows/agents-md-check.yml");
  const releaseWf = read(".github/workflows/debug-apk-release.yml");

  const repoChecks = [
    ["pr-checks.yml changes job", /^\s{2}changes:\s*$/m.test(prChecks)],
    ["pr-checks.yml kotlin-style job", /^\s{2}kotlin-style:\s*$/m.test(prChecks)],
    ["pr-checks.yml PR checks gate", hasRequiredJobName(prChecks, "PR checks gate")],
    ["agents-md-check.yml Secret scan", hasRequiredJobName(agentsCheck, "Secret scan")],
    ["debug-apk-release.yml test job", /^\s{2}test:\s*$/m.test(releaseWf)],
    ["debug-apk-release.yml assemblePerf", releaseWf.includes(":app:assemblePerf")],
    ["debug-apk-release.yml SHA256SUMS.txt", releaseWf.includes("SHA256SUMS.txt")],
    ["debug-apk-release.yml attest-build-provenance", releaseWf.includes("actions/attest-build-provenance")],
  ];
  const repoMissing = repoChecks.filter(([, present]) => !present).map(([label]) => label);

  const readmeChecks = [
    ["changes", readme.includes("`changes`")],
    ["kotlin-style", readme.includes("`kotlin-style`")],
    ["PR checks gate", readme.includes("`PR checks gate`")],
    ["ktlint", readme.includes("`ktlint`")],
    ["Secret scan", readme.includes("`Secret scan`")],
    ["test job", readme.includes("`test` job")],
    ["perf APK", readme.includes("`perf` APK") || readme.includes("`perf` APKs")],
    ["SHA256SUMS.txt", readme.includes("`SHA256SUMS.txt`")],
    ["actions/attest-build-provenance", readme.includes("`actions/attest-build-provenance`")],
  ];
  const docMissing = readmeChecks.filter(([, present]) => !present).map(([label]) => label);

  const hasStaleSkipClaim = /does not run on a pull request that changes only Markdown/i.test(readme);
  const ok = repoMissing.length === 0 && docMissing.length === 0 && !hasStaleSkipClaim;
  return {
    ok,
    expected: "README.md lists current CI jobs and release outputs and omits the stale Markdown-only skip claim",
    actual: ok
      ? "holds"
      : [
          repoMissing.length ? `repo missing: ${repoMissing.join(", ")}` : "",
          docMissing.length ? `README.md missing: ${docMissing.join(", ")}` : "",
          hasStaleSkipClaim ? "stale Markdown-only skip claim still present" : "",
        ]
          .filter(Boolean)
          .join("; "),
  };
});

claim("3", "docs/BUILD.md matches .editorconfig, gradle.properties, local non-Gradle checks, and pr-checks ktlint summary", () => {
  const buildDoc = read("docs/BUILD.md");
  const editorConfig = read(".editorconfig");
  const gradleProps = read("gradle.properties");

  const editorStyleMatch = editorConfig.match(/^\s*ktlint_code_style\s*=\s*(\S+)/m);
  const gradleStyleMatch = gradleProps.match(/^\s*kotlin\.code\.style\s*=\s*(\S+)/m);
  const editorStyle = editorStyleMatch ? editorStyleMatch[1] : null;
  const gradleStyle = gradleStyleMatch ? gradleStyleMatch[1] : null;

  const issues = [];
  if (!editorStyle) issues.push(".editorconfig missing ktlint_code_style");
  if (!gradleStyle) issues.push("gradle.properties missing kotlin.code.style");

  if (editorStyle && !buildDoc.includes(`ktlint_code_style = ${editorStyle}`)) {
    issues.push(`docs/BUILD.md missing ktlint_code_style = ${editorStyle}`);
  }
  if (gradleStyle && !buildDoc.includes(`kotlin.code.style=${gradleStyle}`)) {
    issues.push(`docs/BUILD.md missing kotlin.code.style=${gradleStyle}`);
  }
  const stylesAlign =
    editorStyle === gradleStyle || (editorStyle === "ktlint_official" && gradleStyle === "official");
  if (editorStyle && gradleStyle && !stylesAlign && /aligned with `kotlin\.code\.style=/i.test(buildDoc)) {
    issues.push("docs/BUILD.md falsely claims .editorconfig aligns with gradle.properties kotlin.code.style");
  }

  const requiredLocalChecks = [
    "node scripts/check-agents-md.mjs",
    'ktlint "app/src/**/*.kt" "**/*.kts"',
    ".githooks/pre-commit",
  ];
  for (const needle of requiredLocalChecks) {
    if (!buildDoc.includes(needle)) issues.push(`docs/BUILD.md missing ${needle}`);
  }

  const notInRepoStart = buildDoc.indexOf("## Not in this repository");
  const notInRepoSection = notInRepoStart >= 0 ? buildDoc.slice(notInRepoStart, buildDoc.indexOf("\n## ", notInRepoStart + 1)) : "";
  if (!notInRepoSection.includes("ktlint")) {
    issues.push("docs/BUILD.md Not in this repository section missing ktlint in pr-checks.yml summary");
  }

  const ok = issues.length === 0;
  return {
    ok,
    expected: "docs/BUILD.md matches .editorconfig and gradle.properties style settings, lists local non-Gradle checks, and includes ktlint in pr-checks.yml summary",
    actual: ok ? "holds" : issues.join("; "),
  };
});

// ---------------------------------------------------------------------------
// Section 6: Rules
// ---------------------------------------------------------------------------

claim("6.4", "the workflow count matches AGENTS.md", () =>
  numberClaim("the workflow count", /`FACT:` (\w+) workflows exist/, () =>
    readdirSync(join(ROOT, ".github/workflows")).filter((f) => /\.ya?ml$/.test(f)).length,
  ),
);

claim("6.12", "0 hardcoded colors outside designsystem/ and theme/", () => {
  const re = /Color\(0x|Color\.White|Color\.Black|Color\.Gray/;
  const files = walkFiles("app/src/main/java/ai/duagenai/design", { exts: [".kt"] })
    .filter((f) => !f.includes("/core/designsystem/") && !f.includes("/theme/"));
  let n = 0;
  for (const f of files) {
    for (const line of read(f).split("\n")) {
      if (re.test(line)) n += 1;
    }
  }
  return eq(0, n);
});

claim("6.12", "0 raw TextStyle( calls outside core/designsystem/", () => {
  // Word boundary excludes PlatformTextStyle(, ProvideTextStyle(, and
  // NotificationCompat.BigTextStyle( while catching raw TextStyle( calls.
  const re = /\bTextStyle\(/;
  const files = walkFiles("app/src/main/java/ai/duagenai/design", { exts: [".kt"] })
    .filter((f) => !f.includes("/core/designsystem/"));
  const hits = [];
  for (const f of files) {
    const lines = read(f).split("\n");
    lines.forEach((line, i) => {
      if (re.test(line)) hits.push(`${f}:${i + 1}`);
    });
  }
  return {
    ok: hits.length === 0,
    expected: "0 raw TextStyle( calls",
    actual: hits.length ? `${hits.length} (${hits.join(", ")})` : "0",
  };
});

claim("6.13", "TouchTargets.kt exists", () =>
  present("app/src/main/java/ai/duagenai/design/core/ui/TouchTargets.kt"),
);

claim("6.14", "strings.xml is the one copy source", () =>
  present("app/src/main/res/values/strings.xml"),
);

claim("6.14", "text literal count in app/src/main/java matches AGENTS.md", () =>
  numberClaim("the text literal count", /(\d+) `text = "\.\.\."` literals remain in `app\/src\/main\/java`/, () =>
    // Any letter outside a ${template}, so "· ${count}" is not counted as copy.
    grepLineCount(/text = "(?:[^"$A-Za-z]|\$\{[^}]*\}|\$\w+)*[A-Za-z]/, ["app/src/main/java"], { exts: [".kt"] }),
  ),
);

// `text = "..."` alone missed `Text("...")` and `contentDescription = "..."`,
// so 12 + 21 literals sat in screens/ while the claim said 0.
claim("6.14", "Text(\"...\") literal count in app/src/main/java matches AGENTS.md", () =>
  numberClaim("the Text literal count", /(\d+) `Text\("\.\.\."\)` literals/, () =>
    grepLineCount(/Text\("[A-Za-z]/, ["app/src/main/java"], { exts: [".kt"] }),
  ),
);
claim("6.14", "contentDescription literal count in app/src/main/java matches AGENTS.md", () =>
  numberClaim("the contentDescription literal count", /(\d+) `contentDescription = "\.\.\."` literals/, () =>
    // Non-empty only: `contentDescription = ""` is a deliberate decorative marker.
    grepLineCount(/contentDescription = "[^"]/, ["app/src/main/java"], { exts: [".kt"] }),
  ),
);
claim("6.14", "SheetColumn(title = \"...\") literal count in app/src/main/java matches AGENTS.md", () =>
  numberClaim("the SheetColumn title literal count", /(\d+) `SheetColumn\(title = "\.\.\."\)` literals/, () =>
    grepLineCount(/SheetColumn\([^)]*title\s*=\s*"/, ["app/src/main/java"], { exts: [".kt"] }),
  ),
);
claim("6.14", "SheetSectionLabel(\"...\") literal count in app/src/main/java matches AGENTS.md", () =>
  numberClaim("the SheetSectionLabel literal count", /(\d+) `SheetSectionLabel\("\.\.\."\)` literals/, () =>
    grepLineCount(/SheetSectionLabel\s*\(\s*(?:text\s*=\s*)?"/, ["app/src/main/java"], { exts: [".kt"] }),
  ),
);
claim("6.14", "SectionLabel(\"...\") literal count in app/src/main/java matches AGENTS.md", () =>
  numberClaim("the SectionLabel literal count", /(\d+) `SectionLabel\("\.\.\."\)` literals/, () =>
    grepLineCount(/\bSectionLabel\s*\(\s*(?:text\s*=\s*)?"/, ["app/src/main/java"], { exts: [".kt"] }),
  ),
);
claim("6.14", "const val *_LABEL = \"...\" declaration count in app/src/main/java matches AGENTS.md", () =>
  numberClaim("the const val *_LABEL declaration count", /(\d+) `const val \*_LABEL = "\.\.\."` declarations/, () =>
    grepLineCount(/^\s*(?:(?:public|internal)\s+)?const\s+val\s+[A-Z0-9_]*_LABEL\s*=\s*"/, ["app/src/main/java"], { exts: [".kt"] }),
  ),
);

claim("6.16", "no Room, no schema directory, no migration file, no SQL", () => {
  const sql = countFiles("app/src", ".sql");
  const room = grepLineCount(/androidx\.room/, ["app"], { exts: [".kt", ".kts"] });
  return {
    ok: sql === 0 && room === 0 && !exists("app/schemas"),
    expected: "0 SQL files, 0 Room refs, no app/schemas",
    actual: `${sql} SQL, ${room} Room refs, schemas ${exists("app/schemas") ? "present" : "absent"}`,
  };
});

claim("6.17", "DuaAgentSkills is removed and 0 hardcoded skill ids remain in app/src/main", () => {
  const sheets = read("app/src/main/java/ai/duagenai/design/core/ui/ComposerSheets.kt");
  const agents = readRules();
  const needles = [
    "DuaAgentSkills",
    "DEFAULT_DUA_SKILLS",
    "frontend-developer",
    "backend-architect",
    "api-tester",
    "devops-automator",
    "code-reviewer",
  ];
  const counts = needles.map((n) => `${n}=${grepOccurrences(n, ["app/src/main"])}`);
  const ok =
    !sheets.includes("object DuaAgentSkills") &&
    agents.includes("0 hardcoded skills in `app/src/main`") &&
    counts.every((c) => c.endsWith("=0"));
  return {
    ok,
    expected: "AGENTS.md states 0 hardcoded skills and every starter skill id has 0 matches in app/src/main",
    actual: counts.join(", "),
  };
});

claim("6.17", "BaseRemoteRepository maps the official agent id dua-ai (no legacy alias) to the shown name Dua", () => {
  const src = read("app/src/main/java/ai/duagenai/design/core/data/BaseRemoteRepository.kt") + read("app/src/main/java/ai/duagenai/design/core/data/ConversationsRepository.kt");
  const ok =
    src.includes('OFFICIAL_AGENT_ID = "dua-ai"') &&
    !src.includes("LEGACY_OFFICIAL_AGENT_ID") &&
    src.includes("isOfficialAgentId(agentId) -> DUA_AI_TITLE") &&
    read("app/src/main/java/ai/duagenai/design/core/common/HomeSupport.kt").includes('DUA_AI_TITLE = "Dua"') &&
    read("app/src/main/res/values/strings.xml").includes('<string name="dua_ai_title">Dua</string>');
  return {
    ok,
    expected: "BaseRemoteRepository maps isOfficialAgentId (dua-ai only) to DUA_AI_TITLE, which is Dua in code and strings.xml",
    actual: ok ? "found" : "mapping not found",
  };
});

claim("6.17", "BaseRemoteRepository blocks delete via isOfficialAgentId", () =>
  has(
    "app/src/main/java/ai/duagenai/design/core/data/AgentsRepository.kt",
    "if (isOfficialAgentId(id))",
  ),
);

claim("6.17", "InMemorySkillsDataSource no longer seeds isStarter = true", () => {
  const src = read("app/src/main/java/ai/duagenai/design/core/data/BaseRemoteRepository.kt") + read("app/src/main/java/ai/duagenai/design/core/data/SkillsRepository.kt");
  const hasSeed = src.includes("isStarter = true") || src.includes("Starter skills cannot be deleted.");
  return {
    ok: !hasSeed,
    expected: "no isStarter = true seeding or starter delete block in BaseRemoteRepository.kt",
    actual: hasSeed ? "present" : "absent",
  };
});

claim("6.17", "HomeScreen hero card is the only Dua AI row and AGENTS.md says so", () => {
  const src =
    read("app/src/main/java/ai/duagenai/design/feature/home/ui/AgentHomeList.kt") +
    read("app/src/main/java/ai/duagenai/design/feature/home/ui/HomeScreen.kt");
  const agents = readRules();
  const ok =
    src.includes("fun DuaAiHeroCard(") &&
    src.includes("R.string.dua_ai_title") &&
    !src.includes("PERSONAL_AGENT_TITLE") &&
    !src.includes("home_pinned_official_row") &&
    agents.includes("does not repeat Dua AI as a pinned row");
  return {
    ok,
    expected: "hero card only, no home_pinned_official_row, AGENTS.md states that",
    actual: ok ? "found" : "hero card or pinned-row claim failed",
  };
});

claim("6.17", "personal-agent id and display-name counts match AGENTS.md", () => {
  const src = readRules();
  const m = src.match(/(\d+) matches for the literal `personal-agent` id across `app\/src`, and (\d+) for the display-name forms/);
  if (!m) {
    return { ok: false, expected: "AGENTS.md states both counts", actual: "sentence not found" };
  }
  const claimedId = Number(m[1]);
  const claimedName = Number(m[2]);
  const actualId = grepOccurrences("personal-agent", ["app/src"]);
  const actualName =
    grepOccurrences("Personal Agent", ["app/src"]) +
    grepOccurrences("PERSONAL_AGENT", ["app/src"]);
  return {
    ok: claimedId === actualId && claimedName === actualName,
    expected: `AGENTS.md says id=${claimedId}, display-name=${claimedName}`,
    actual: `id=${actualId}, display-name=${actualName}`,
  };
});
claim("6.17", "retired official-agent and task names have 0 matches in app/src", () => {
  const src = readRules();
  const stated = src.includes("0 matches for the retired official-agent and task names");
  const counts = ["dua-work", "dua-agent", "Dua Work", "/api/orhan"].map((needle) => {
    let count = grepOccurrences(needle, ["app/src"]);
    // The owner-approved "Dua Workspace" title of the main chat contains
    // the retired name as a prefix; the retired name itself remains forbidden.
    if (needle === "Dua Work") count -= grepOccurrences("Dua Workspace", ["app/src"]);
    return `${needle}=${count}`;
  });
  const ok = stated && counts.every((c) => c.endsWith("=0"));
  return {
    ok,
    expected: "AGENTS.md states 0 and every name has 0 matches",
    actual: `${stated ? "stated" : "sentence missing"}; ${counts.join(", ")}`,
  };
});
// ---------------------------------------------------------------------------
// Rule 6.9: Anti-Duplicate Guard
// ---------------------------------------------------------------------------

claim("6.9", "no duplicate-style filenames (V2, New, Copy, Old, Backup, Temp, Alt, Final)", () => {
  const banned = /(V\d+|New|Copy|Old|Backup|Temp|Alt|Final)\.(kt|java|xml|kts|mjs|js|ts|tsx)$/i;
  const badFiles = walkFiles("app/src").filter((f) => banned.test(f.split("/").pop()));
  return {
    ok: badFiles.length === 0,
    expected: "0 banned duplicate filenames",
    actual: badFiles.length === 0 ? "0 found" : `found: ${badFiles.join(", ")}`,
  };
});

claim("6.9", "every Kotlin filename under app/src/main/java is unique across folders", () => {
  const files = walkFiles("app/src/main/java", { exts: [".kt"] });
  const byName = new Map();
  for (const f of files) {
    const name = f.split("/").pop();
    if (!byName.has(name)) byName.set(name, []);
    byName.get(name).push(f);
  }
  const dupes = [...byName.entries()]
    .filter(([, paths]) => paths.length > 1)
    .map(([name, paths]) => `${name} (${paths.join(" vs ")})`);
  return {
    ok: dupes.length === 0,
    expected: "all .kt filenames unique",
    actual: dupes.length === 0 ? "all unique" : `duplicates: ${dupes.join("; ")}`,
  };
});

claim("6.9", "no unapproved top-level folders under ai/duagenai/design/", () => {
  const base = "app/src/main/java/ai/duagenai/design";
  const allowed = new Set(["core", "duaavatar", "data", "feature", "nav", "screens"]);
  const extra = readdirSync(join(ROOT, base), { withFileTypes: true })
    .filter((e) => e.isDirectory() && !allowed.has(e.name))
    .map((e) => e.name);
  return {
    ok: extra.length === 0,
    expected: `only ${[...allowed].join(", ")}`,
    actual: extra.length === 0 ? "clean" : `unapproved folders: ${extra.join(", ")}`,
  };
});

// ---------------------------------------------------------------------------
// Section 7: Cross-repo
// ---------------------------------------------------------------------------

claim("7", "RemoteChatDataSource.kt cites sse.mjs", () =>
  has("app/src/main/java/ai/duagenai/design/core/data/RemoteChatDataSource.kt", "sse.mjs"),
);
claim("7", "ChatStreamParser.kt cites sse.mjs", () =>
  has("app/src/main/java/ai/duagenai/design/core/data/ChatStreamParser.kt", "sse.mjs"),
);
claim("7", "ChatTranscriptStoreTest.kt cites sse.mjs", () =>
  has("app/src/test/java/ai/duagenai/design/core/data/ChatTranscriptStoreTest.kt", "sse.mjs"),
);
claim("7", "X-Dua-Native: 1 is sent from JsonHttpClient", () =>
  has("app/src/main/java/ai/duagenai/design/core/network/JsonHttpClient.kt", '"X-Dua-Native", "1"'),
);
claim("7", "instanceFollowRedirects is false on authenticated requests", () =>
  has("app/src/main/java/ai/duagenai/design/core/network/JsonHttpClient.kt", "instanceFollowRedirects = false"),
);

// ---------------------------------------------------------------------------
// Section 9: Known defects
// ---------------------------------------------------------------------------

// Fixed: the Apps Script secret and its client are gone. The check is kept and
// inverted rather than deleted, so a reintroduction fails here.
claim("9", "ApiConfig no longer declares sheetSecretKey", () => {
  const src = read("app/src/main/java/ai/duagenai/design/core/network/ApiConfig.kt");
  const there = src.includes("sheetSecretKey") || src.includes("SHEET_WEB_APP_URL");
  return {
    ok: !there,
    expected: "no sheetSecretKey / SHEET_WEB_APP_URL in ApiConfig.kt",
    actual: there ? "present" : "absent",
  };
});
claim("9", "SheetBackendClient is deleted", () =>
  absent("app/src/main/java/ai/duagenai/design/screens/SheetBackendClient.kt"),
);
claim("9", "SheetBackendClient is not present in data/", () =>
  absent("app/src/main/java/ai/duagenai/design/data/SheetBackendClient.kt"),
);
// Fixed: allowBackup is disabled in AndroidManifest.xml. Kept inverted so re-enabling fails CI.
claim("9", "allowBackup is disabled in AndroidManifest.xml", () =>
  has("app/src/main/AndroidManifest.xml", 'android:allowBackup="false"'),
);
claim("9", "SessionStore stores the token in noBackupFilesDir", () =>
  has("app/src/main/java/ai/duagenai/design/core/auth/SessionStore.kt", "noBackupFilesDir"),
);
claim("9", "the oversized test class line count matches AGENTS.md", () => {
  const claimed = claimedNumber(/One (\d+)-line test class in `nav\/`/);
  if (claimed === null) {
    return { ok: false, expected: "AGENTS.md states the test class size", actual: "sentence not found" };
  }
  // The claim is about a test class, so only app/src/test counts. The nav
  // package also holds a 1148-line production file, which is not the claim.
  // Replaces `find app/src/test -name '*.kt' -path '*nav*' -exec wc -l {} +`.
  // wc -l counts newline characters, so count those rather than split()
  // length, which would add one for a file with no trailing newline.
  const big = walkFiles("app/src/test", { exts: [".kt"] })
    .filter((p) => p.includes("nav"))
    .map((p) => [String((readFileSync(join(ROOT, p), "utf8").match(/\n/g) || []).length), p])
    .filter(([n]) => Number(n) > 1000)
    .map(([n, p]) => `${n} ${p}`);
  const ok = big.length === 1 && big[0].startsWith(`${claimed} `);
  return {
    ok,
    expected: `AGENTS.md says ${claimed}, and exactly one test file over 1000 lines`,
    actual: big.join(", ") || "no test file over 1000 lines",
  };
});
claim("9", "Robolectric @Config(sdk = [34]) in every test file that uses @Config", () => {
  const files = grepFiles(/@Config/, "app/src/test");
  // One file also passes qualifiers, so match the sdk argument, not the
  // whole annotation.
  const pinned = grepFiles(/@Config\(sdk = \[34\]/, "app/src/test");
  return {
    ok: files.length > 0 && files.length === pinned.length,
    expected: "every test file with @Config pins sdk 34",
    actual: `${files.length} files with @Config, ${pinned.length} pinned to 34`,
  };
});
claim("9", "the SDK 34 Robolectric jar is a Gradle dependency", () =>
  has(
    "app/build.gradle.kts",
    "org.robolectric:android-all-instrumented:14-robolectric-10818077-i7",
  ),
);
// Fixed: RECORD_AUDIO is now declared and requested at runtime by VoiceLiveScreen.
claim("9", "RECORD_AUDIO is declared in the manifest", () =>
  has("app/src/main/AndroidManifest.xml", "android.permission.RECORD_AUDIO"),
);
claim("9", "RECORD_AUDIO is requested at runtime from Kotlin", () => {
  const hook = read("app/src/main/java/ai/duagenai/design/core/ui/NotificationPermission.kt");
  // VoiceLiveScreen moved out of ChatScreen.kt into feature/voice/ui/VoiceLiveScreen.kt.
  const screen = read("app/src/main/java/ai/duagenai/design/feature/voice/ui/VoiceLiveScreen.kt");
  const ok =
    hook.includes("Manifest.permission.RECORD_AUDIO") &&
    hook.includes("ActivityResultContracts.RequestPermission()") &&
    screen.includes("rememberAudioPermission()") &&
    screen.includes("RequestAudioPermissionOnOpen(");
  return {
    ok,
    expected: "NotificationPermission.kt requests RECORD_AUDIO and VoiceLiveScreen.kt wires the mic permission",
    actual: ok ? "present" : "missing",
  };
});

// Fixed: POST_NOTIFICATIONS is now declared and requested at runtime. Kept as
// an assertion so removing either half fails CI instead of silently restoring
// the defect where the switches persisted and nothing could be delivered.
claim("9", "POST_NOTIFICATIONS is declared in the manifest", () =>
  has("app/src/main/AndroidManifest.xml", "android.permission.POST_NOTIFICATIONS"),
);
claim("9", "POST_NOTIFICATIONS is requested at runtime from Kotlin", () => {
  const src = read("app/src/main/java/ai/duagenai/design/core/ui/NotificationPermission.kt");
  const ok =
    src.includes("Manifest.permission.POST_NOTIFICATIONS") &&
    src.includes("Build.VERSION_CODES.TIRAMISU") &&
    src.includes("ActivityResultContracts.RequestPermission()");
  return {
    ok,
    expected: "NotificationPermission.kt requests POST_NOTIFICATIONS, guarded by TIRAMISU",
    actual: ok ? "present" : "missing",
  };
});
claim("9", "NotificationsScreen uses the notification permission hook", () => {
  const mainSrc = read("app/src/main/java/ai/duagenai/design/nav/MainActivity.kt");
  const screenSrc = read("app/src/main/java/ai/duagenai/design/feature/settings/ui/NotificationsScreen.kt");
  const whenIdx = mainSrc.indexOf("when (onboardingDone)");
  const postOnboarding = whenIdx >= 0 ? mainSrc.slice(whenIdx) : "";
  const ok =
    postOnboarding.includes("rememberNotificationPermission()") &&
    postOnboarding.includes("RequestNotificationPermissionOnOpen(") &&
    screenSrc.includes("rememberNotificationPermission()") &&
    screenSrc.includes("openSettings");
  return {
    ok,
    expected: "MainActivity requests notifications after onboardingDone and NotificationsScreen wires rememberNotificationPermission + openSettings",
    actual: ok ? "present" : "missing",
  };
});

// ---------------------------------------------------------------------------
// Claims that cannot be checked mechanically, listed so they are not forgotten
// ---------------------------------------------------------------------------

claim("6.19", "HomeTab is the owner's five destinations and chat Explore more opens the Agents tab", () => {
  const home = read("app/src/main/java/ai/duagenai/design/feature/home/ui/HomeScreen.kt");
  const homeTabSrc = read("app/src/main/java/ai/duagenai/design/core/model/HomeTab.kt");
  const agentHome = read("app/src/main/java/ai/duagenai/design/feature/home/ui/AgentHomeList.kt");
  const enumStart = homeTabSrc.indexOf("enum class HomeTab");
  const enumBody = enumStart >= 0 ? homeTabSrc.slice(enumStart, homeTabSrc.indexOf("\n}", enumStart)) : "";
  const tabs = [...enumBody.matchAll(/^\s{4}(\w+)\(R\.string\./gm)].map((m) => m[1]);
  const chat = read("app/src/main/java/ai/duagenai/design/feature/chat/navigation/ChatEntries.kt");
  const agents = readRules();
  const ok = tabs.join(",") === "Dua,Chats,Space,Computers,Managed"
    && /onOpenAgentCatalog = \{\s*agentsViewModel\.selectTab\(AgentsTab\.Agents\)\s*navigator\.navigateToTab\(HomeTab\.Managed\)/.test(chat)
    && !read("app/src/main/java/ai/duagenai/design/feature/agentcatalog/ui/AgentCatalogScreen.kt").includes("fun AgentCatalogScreen(")
    && read("app/src/main/java/ai/duagenai/design/feature/agentcatalog/navigation/AgentCatalogEntries.kt").includes("navigator.popBack()")
    && agents.includes("the ready-made agent catalog screen and the Agents tab's ready-made section are deleted")
    && agents.includes("`HomeTab` has five destinations: the dock's Chats, Agents chats, Space and Computers, and Agents in the Agents chats top bar")
    && home.includes("onOpenAgents = { onSelectTab(HomeTab.Managed) },") && agentHome.includes('testTag("chats_home_agents")')
    && !home.includes("dua_home_top_plugins") && !home.includes("dua_home_top_agents")
    && read("app/src/main/java/ai/duagenai/design/feature/home/navigation/HomeEntries.kt").includes("LocalMainChatChrome provides")
    && agents.includes("the greeting home is removed and the Everything chat is the main screen");
  return {
    ok,
    expected: "HomeTab is Dua, Chats, Space, Computers, Managed, Agents opens from Agents chats, the Everything chat is the main screen, Explore more opens the Agents tab, and the catalog screen is gone",
    actual: ok ? "holds" : "HomeTab is " + (tabs.join(", ") || "not found") + " or Explore more routing drifted",
  };
});

claim("6.19", "ready-made agents are a list in the Agents tab with no categories, and an added agent is not installed again", () => {
  const pane = read("app/src/main/java/ai/duagenai/design/feature/agents/ui/ReadyMadeAgents.kt");
  const vm = read("app/src/main/java/ai/duagenai/design/feature/agents/ui/AgentsViewModel.kt");
  const ok = pane.includes("fun AgentsListPills(")
    && !pane.includes("category =")
    && vm.includes("isInMyAgents(current, now.agents)) return")
    && readRules().includes("ready-made agents are back as a list in the Agents tab, not as a screen");
  return {
    ok,
    expected: "AgentsListPills, no category filter, and the isInMyAgents guard in addReadyMade",
    actual: ok ? "holds" : "the pills, the guard or the decision text drifted",
  };
});

claim("1", "the Sidebar draws the owner's chat channels as Dua-Duet ChannelsDrawerSheet", () => {
  const drawer = read("app/src/main/java/ai/duagenai/design/core/ui/SidebarDrawer.kt");
  const host = read("app/src/main/java/ai/duagenai/design/nav/DuaGenAINavHost.kt");
  const agents = readRules();
  const ok = drawer.includes("Dua-Duet `ChannelsDrawerSheet`")
    && drawer.includes("drawer_channel_everything")
    && drawer.includes("drawer_chat_pill")
    && read("app/src/main/java/ai/duagenai/design/core/data/ChatChannelsRepository.kt").includes('CHAT_CHANNELS_PATH = "/api/chat-channels"')
    && host.includes('openChat(chatId = "dua-${channel.id}"')
    && drawer.includes("drawer_new_channel_button")
    && read("app/src/main/java/ai/duagenai/design/core/ui/NewChannelDialog.kt").includes("Dua-Duet `NewChannelDialog`")
    && agents.includes("The \"Channels\" heading ends with \"+\" (New channel), which opens `NewChannelDialog`")
    && read("app/src/main/java/ai/duagenai/design/feature/chat/navigation/ChatEntries.kt").includes("ChannelInfoSheet(")
    && read("app/src/main/java/ai/duagenai/design/core/data/ChatChannelsRepository.kt").includes("suspend fun deleteRule(")
    && agents.includes("In a channel's chat the name pill opens `ChannelInfoSheet`")
    && read("app/src/main/java/ai/duagenai/design/core/data/RemoteChatDataSource.kt").includes('payload.put("channelLinks", true)')
    && read("app/src/main/java/ai/duagenai/design/core/common/ChatSupport.kt").includes("fun channelIdOf(")
    && agents.includes("Every Dua AI engine turn sends `channelRules: true` and `channelLinks: true`")
    && agents.includes("The Sidebar follows Dua-Duet `ChannelsDrawerSheet` (owner decision 19 Dec 2026)")
    && agents.includes("`SidebarHost` in `core/ui/SidebarDrawer.kt` slides the whole screen aside")
    && drawer.includes("fun SidebarHost(")
    && read("app/src/main/java/ai/duagenai/design/nav/DuaGenAINavHost.kt").includes("SidebarHost(");
  return {
    ok,
    expected: "SidebarDrawer draws the Everything row and channels from /api/chat-channels; a channel opens dua-<id>",
    actual: ok ? "holds" : "the Sidebar channels drifted from AGENTS.md",
  };
});

claim("1", "the Space shell has the menu, title and new-item header", () => {
  const shell = read("app/src/main/java/ai/duagenai/design/core/ui/SpaceShared.kt");
  const agents = readRules();
  const ok = shell.includes("space_new_button") && !shell.includes("space_global_search_button")
    && !shell.includes("DuaCollapsingTopBar")
    && !shell.includes("DuaCollapsingLargeTitle")
    && !shell.includes("onOpenNotifications")
    && read("app/src/main/java/ai/duagenai/design/feature/artifacts/ui/ArtifactItems.kt").includes("internal fun artifactTypeIcon(")
    && agents.includes("a tile with the icon of the type (`artifactTypeIcon`) or the picture")
    && read("app/src/main/java/ai/duagenai/design/feature/memory/ui/MemoryCards.kt").includes("internal fun MemoryRow(")
    && agents.includes("Memory rows are `MemoryRow` in `feature/memory/ui/MemoryCards.kt`")
    && agents.includes("There is no bell: Notifications opens from the Sidebar.");
  return {
    ok,
    expected: "SpaceShell draws the header with space_new_button, no bell, no search circle and no collapsing title",
    actual: ok ? "holds" : "the Space header drifted from AGENTS.md",
  };
});

claim("1", "the Agents screen has the Dua-Duet header, underline tabs and inline search", () => {
  const screen = read("app/src/main/java/ai/duagenai/design/feature/agents/ui/AgentsScreen.kt");
  const agents = readRules();
  const ok = screen.includes("private fun AgentsTopBar(")
    && screen.includes('testTag("agents_back")') && !screen.includes("bottomBar")
    && agents.includes("as this screen has no dock (owner decision 23 Dec 2026)")
    && screen.includes("private fun AgentsUnderlineTabs(")
    && screen.includes("DuaSearchField(")
    && screen.includes("onManage = { onManageAgent(agent.id, agent.name) }")
    && agents.includes("Each agent is a Dua-Duet `AgentCard`")
    && !screen.includes("DuaCollapsingTopBar")
    && !screen.includes("agentsInlineSearch")
    && agents.includes("follows the Dua-Duet `AgentsScreen` header (owner decision 19 Dec 2026)");
  return {
    ok,
    expected: "AgentsTopBar, AgentsUnderlineTabs and DuaSearchField, no collapsing top bar, no agentsInlineSearch flag",
    actual: ok ? "holds" : "the Agents header drifted from AGENTS.md",
  };
});

claim("6.19", "the Code screen, Soon rows and demo create tiles are deleted, Code goes straight back", () => {
  const codeEntries = read("app/src/main/java/ai/duagenai/design/feature/code/navigation/CodeEntries.kt");
  const drawer = read("app/src/main/java/ai/duagenai/design/core/ui/SidebarDrawer.kt");
  const features = read("app/src/main/java/ai/duagenai/design/core/common/DuaFeatures.kt");
  const sheets = read("app/src/main/java/ai/duagenai/design/core/ui/ComposerSheets.kt")
    + "\n"
    + read("app/src/main/java/ai/duagenai/design/core/ui/QuickActionSheetContent.kt");
  const agents = readRules();
  const gone = !existsSync("app/src/main/java/ai/duagenai/design/feature/code/ui/DuaCodeScreen.kt");
  const ok = gone
    && codeEntries.includes("navigator.popBack()") && !codeEntries.includes("DuaCodeRoute")
    && !/\b(Code|Library|Images|Videos|Meetings)\(R\.string/.test(drawer)
    && !/var (code|soonRows|demoCreateTiles)\b/.test(features)
    && !sheets.includes("quick_actions_spreadsheet") && !sheets.includes("quick_actions_music") && !sheets.includes("quick_actions_3d_model")
    && agents.includes("the hidden Code screen, the Sidebar \"Soon\" rows (Library, Images, Videos, Meetings) and the demo Spreadsheet, Music and 3D model create tiles are deleted");
  return {
    ok,
    expected: "DuaCodeScreen.kt gone, CodeEntries pops back, no Code/Soon drawer rows, no code/soonRows/demoCreateTiles flags, no demo tiles",
    actual: ok ? "holds" : "a deleted part is still in the code or AGENTS.md drifted",
  };
});

claim("6.19", "the Skill library screen is deleted and SkillLibrary goes straight back", () => {
  const entries = read("app/src/main/java/ai/duagenai/design/feature/skills/navigation/SkillsEntries.kt");
  const sheet = read("app/src/main/java/ai/duagenai/design/core/ui/QuickSkillsSheet.kt");
  const agents = readRules();
  const gone = !existsSync("app/src/main/java/ai/duagenai/design/feature/skills/ui/SkillLibraryScreen.kt");
  const ok = gone
    && entries.includes("navigator.popBack()") && !entries.includes("SkillLibraryScreen")
    && !sheet.includes("onBrowseAll") && !sheet.includes("quick_skills_browse_all")
    && agents.includes("the Skill library screen is deleted, with its Browse all link");
  return {
    ok,
    expected: "SkillLibraryScreen.kt gone, SkillsEntries pops back, no Browse all in QuickSkillsSheet",
    actual: ok ? "holds" : "the Skill library is still in the code or AGENTS.md drifted",
  };
});

claim("6.19", "the Avatar editor is deleted and AvatarPicker goes straight back", () => {
  const entries = read("app/src/main/java/ai/duagenai/design/feature/avatar/navigation/AvatarEntries.kt");
  const create = read("app/src/main/java/ai/duagenai/design/feature/agentcatalog/ui/AgentCatalogScreen.kt");
  const settings = read("app/src/main/java/ai/duagenai/design/feature/agentprofile/ui/DuaAgentSettingsScreen.kt");
  const agents = readRules();
  const gone = !existsSync("app/src/main/java/ai/duagenai/design/feature/avatar/ui/AvatarEditorScreen.kt")
    && !existsSync("app/src/main/java/ai/duagenai/design/core/ui/AgentLookSheet.kt");
  const ok = gone
    && entries.includes("navigator.popBack()")
    && !create.includes("AvatarEditorScreen") && !settings.includes("AvatarEditorScreen")
    && !settings.includes("agent_settings_change_photo")
    && settings.includes("if (!isOfficialAgentThread(agentId)) {")
    && settings.includes("AgentLookPicker(")
    && existsSync("app/src/main/java/ai/duagenai/design/feature/agentprofile/ui/AgentLookPicker.kt")
    && agents.includes("the Avatar editor is deleted for agents too")
    && agents.includes("`AgentLookPicker` in `feature/agentprofile/ui/AgentLookPicker.kt`");
  return {
    ok,
    expected: "AvatarEditorScreen.kt and AgentLookSheet.kt gone, no full-screen editor, AgentLookPicker inside Edit agent for all but Dua AI, AvatarEntries pops back",
    actual: ok ? "holds" : "the Avatar editor is still in the code or AGENTS.md drifted",
  };
});

claim("6.19", "a channel's schedules are made on the Schedule screen with its conversation", () => {
  const vm = read("app/src/main/java/ai/duagenai/design/feature/agents/ui/AgentsViewModel.kt");
  const sheet = read("app/src/main/java/ai/duagenai/design/core/ui/ChannelInfoSheet.kt");
  const worker = read("app/src/main/java/ai/duagenai/design/core/notifications/NotificationSyncWorker.kt");
  const agents = readRules();
  const ok = vm.includes("fun openScheduleForChannel(")
    && vm.includes('repo.addTrigger(id, "schedule", cron, prompt, channelId, enabled)')
    && sheet.includes("onManageSchedules")
    && worker.includes("internal fun notificationNavTarget(")
    && agents.includes("its \"Add or manage schedules\" opens the Schedule screen for that channel");
  return {
    ok,
    expected: "Channel info opens the Schedule screen for the channel, a new schedule carries its conversationId, its notification opens the chat",
    actual: ok ? "holds" : "channel schedules drifted from AGENTS.md",
  };
});

claim("6.19", "the Workspace Pulse and the prompt chips are deleted", () => {
  const home = read("app/src/main/java/ai/duagenai/design/feature/home/ui/HomeScreen.kt");
  const tasks = read("app/src/main/java/ai/duagenai/design/core/data/TaskDataSources.kt");
  const agents = readRules();
  const ok = !existsSync(join(ROOT, "app/src/main/java/ai/duagenai/design/feature/home/ui/HomePulse.kt"))
    && !home.includes("HomeWorkspacePulse(") && !home.includes("HomeSmartPrompts(") && !tasks.includes("fun pulseTasks(")
    && agents.includes("has no Workspace Pulse and no prompt chips; their unused code is deleted");
  return {
    ok,
    expected: "no HomePulse.kt, HomeWorkspacePulse, HomeSmartPrompts or pulseTasks",
    actual: ok ? "holds" : "Workspace Pulse or prompt chip code is back",
  };
});

claim("6.19", "All tasks opens from the hub with Back and the shared DuaTopBar pieces", () => {
  const tasks = read("app/src/main/java/ai/duagenai/design/feature/tasks/ui/DuaTasksScreen.kt");
  const bar = read("app/src/main/java/ai/duagenai/design/core/ui/DuaTopBar.kt");
  const home = read("app/src/main/java/ai/duagenai/design/feature/home/ui/HomeScreen.kt");
  const hub = read("app/src/main/java/ai/duagenai/design/feature/home/ui/EverythingHubScreen.kt");
  const agents = readRules();
  const ok = tasks.includes("private fun TasksTopBar(") && !tasks.includes("DuaMenuCircle(") && tasks.includes("tasks_back_button")
    && hub.includes("internal fun EverythingHubScreen(")
    && read("app/src/main/java/ai/duagenai/design/feature/home/navigation/HomeEntries.kt").includes("entry<DuaNavKey.Hub>")
    && bar.includes("fun DuaMenuCircle(")
    && !["fun DuaTopBarCapsule(", "fun DuaTopBarCapsuleButton(", "fun DuaProfileMonogram("].some((f) => bar.includes(f))
    && !home.includes("private fun DuaTopBarCapsuleButton(") && !home.includes("private fun DuaSidebarMenuGlyph(")
    && agents.includes("its top bar is `TasksTopBar`");
  return {
    ok,
    expected: "TasksTopBar in DuaTasksScreen.kt with Back, no menu; EverythingHubScreen behind DuaNavKey.Hub; menu circle shared from DuaTopBar.kt, not copied in HomeScreen.kt; the unused capsule and monogram stay deleted",
    actual: ok ? "holds" : "the Tasks top bar drifted from AGENTS.md",
  };
});

claim("6.19", "All tasks has Active / Done and search, and no Today, status chips or sort menu", () => {
  const filters = read("app/src/main/java/ai/duagenai/design/feature/tasks/ui/TaskFilters.kt");
  const screen = read("app/src/main/java/ai/duagenai/design/feature/tasks/ui/DuaTasksScreen.kt");
  const agents = readRules();
  const ok = ["enum class TasksView { Active, Done }", "internal fun TasksViewTabs(", "internal fun filterTasks("].every((f) => filters.includes(f))
    && screen.includes("filterTasks(tasks, query, view)") && !screen.includes("TasksFilter.Today") && !filters.includes("TaskFilterChipsBar") && !filters.includes("DropdownMenu(")
    && agents.includes("has Active / Done (`TasksView`) across the page");
  return {
    ok,
    expected: "TasksView, TasksViewTabs and filterTasks in TaskFilters.kt, used by DuaTasksScreen; no chips bar or menus",
    actual: ok ? "holds" : "the All tasks filters drifted from AGENTS.md",
  };
});

claim("6.19", "Tasks rows have one labelled button under two plain headings", () => {
  const screen = read("app/src/main/java/ai/duagenai/design/feature/tasks/ui/DuaTasksScreen.kt");
  const agents = readRules();
  const ok = ["internal fun buildTaskSections(", "private fun TaskSectionLabel(", "private fun TaskRunPill("].every((f) => screen.includes(f))
    && agents.includes("Active has two plain headings (`buildTaskSections`)");
  return {
    ok,
    expected: "buildTaskSections, TaskSectionLabel and TaskRunPill in DuaTasksScreen.kt",
    actual: ok ? "holds" : "the Tasks rows drifted from AGENTS.md",
  };
});

claim("1", "Global search has the Dua-Duet sheet header and scope pills", () => {
  const screen = read("app/src/main/java/ai/duagenai/design/feature/search/ui/SearchScreen.kt");
  const agents = readRules();
  const ok = screen.includes("private fun SearchSheetHeader(") && screen.includes("private fun SearchScopePills(")
    && /SearchSheetHeader\(\s*matches =/.test(screen) && !screen.includes("SecondaryScrollableTabRow")
    && !screen.includes("DuaIconButton(onClick = onBack")
    && agents.includes("is being moved to Dua-Duet `GlobalSearchSheet` one PR at a time");
  return {
    ok,
    expected: "SearchScreen draws SearchSheetHeader and SearchScopePills, no underlined tabs, no Back circle",
    actual: ok ? "holds" : "the Global search header drifted from AGENTS.md",
  };
});

claim("1", "Global search results are Dua-Duet section headers and rows", () => {
  const screen = read("app/src/main/java/ai/duagenai/design/feature/search/ui/SearchScreen.kt");
  const agents = readRules();
  const ok = screen.includes("private fun SearchSectionHeader(") && screen.includes("private fun SearchRowShell(")
    && screen.includes("private fun SearchEmpty(") && !screen.includes("DuaCard(") && !screen.includes("ArtifactTiles(")
    && agents.includes("`SearchSectionHeader` (\"QUICK ACTIONS (3)\"");
  return {
    ok,
    expected: "SearchSectionHeader, SearchRowShell and SearchEmpty in SearchScreen.kt, no DuaCard or artifact tiles",
    actual: ok ? "holds" : "the Global search results drifted from AGENTS.md",
  };
});

claim("1", "Global search covers tasks and memories", () => {
  const screen = read("app/src/main/java/ai/duagenai/design/feature/search/ui/SearchScreen.kt");
  const entries = read("app/src/main/java/ai/duagenai/design/feature/search/navigation/SearchEntries.kt");
  const agents = readRules();
  const ok = screen.includes("enum class SearchKind { Chat, Agent, Space, Task, Memory }")
    && screen.includes("SearchScope.Tasks") && screen.includes("SearchScope.Memory")
    && entries.includes("TaskAttention.tasks") && entries.includes("memoryState.memories")
    && entries.includes("TaskOpenRequest.request(result.id)")
    && agents.includes("search also covers the owner's tasks (`TaskAttention.tasks`");
  return {
    ok,
    expected: "SearchKind Task and Memory, fed from TaskAttention.tasks and MemoryUiState.memories in searchEntries",
    actual: ok ? "holds" : "Global search tasks and memories drifted from AGENTS.md",
  };
});

claim("1", "The Computers screen follows Dua-Duet ComputerScreen", () => {
  const screen = read("app/src/main/java/ai/duagenai/design/feature/computers/ui/ComputersScreen.kt");
  const agents = readRules();
  const ok = screen.includes("computers_menu_button") && screen.includes("private fun ComputerCard(")
    && screen.includes("computers_refresh_button") && screen.includes("R.string.computers_missing")
    && !screen.includes("DuaCard(")
    && agents.includes("follows Dua-Duet `ComputerScreen` (owner decision 20 Dec 2026)");
  return {
    ok,
    expected: "Menu and Refresh buttons, ComputerCard and Missing something in ComputersScreen.kt, no DuaCard or Back circle",
    actual: ok ? "holds" : "the Computers screen drifted from AGENTS.md",
  };
});

claim("6.19", "A Tasks row opens the task on its own page", () => {
  const page = read("app/src/main/java/ai/duagenai/design/feature/tasks/ui/TaskPage.kt");
  const screen = read("app/src/main/java/ai/duagenai/design/feature/tasks/ui/DuaTasksScreen.kt");
  const agents = readRules();
  const ok = page.includes("internal fun TaskPage(") && page.includes("BackHandler(onBack = onDismiss)")
    && !page.includes("DuaSheet(")
    && screen.includes("TaskPage(") && screen.includes("onOpen = { openTaskId = task.id }")
    && agents.includes("A tap on a row opens the task on its own page, `TaskPage`");
  return {
    ok,
    expected: "TaskPage in TaskPage.kt, opened from a DuaTasksScreen row",
    actual: ok ? "holds" : "the task page drifted from docs/SCREENS.md",
  };
});

claim("1", "Settings has the Back circle, search in the top row and muted cards", () => {
  const screen = read("app/src/main/java/ai/duagenai/design/feature/settings/ui/SettingsScreen.kt");
  const agents = readRules();
  const settings = screen.slice(screen.indexOf("fun SettingsScreen("));
  const ok = screen.includes("private fun SettingsHeaderCircle(") && screen.includes("internal fun SettingsDuetCard(")
    && settings.includes("settings_header_search_button") && settings.includes("DuaSearchField(")
    && !settings.includes("DuaSubScreenTopBar(") && !settings.includes("segmentedShape(")
    && !screen.includes("settings_token_login_row")
    && agents.includes("Settings (`SettingsScreen` in `feature/settings/ui/SettingsScreen.kt`) is one page of cards");
  return {
    ok,
    expected: "SettingsScreen draws SettingsHeaderCircle, DuaSearchField and SettingsDuetCard, no sub-screen top bar, segmented shapes or Token Login row",
    actual: ok ? "holds" : "the Settings header drifted from AGENTS.md",
  };
});

claim("1", "A task tapped in Global search opens its page", () => {
  const data = read("app/src/main/java/ai/duagenai/design/core/data/TaskDataSources.kt");
  const screen = read("app/src/main/java/ai/duagenai/design/feature/tasks/ui/DuaTasksScreen.kt");
  const tasksEntries = read("app/src/main/java/ai/duagenai/design/feature/tasks/navigation/TasksEntries.kt");
  const agents = readRules();
  const ok = data.includes("object TaskOpenRequest") && screen.includes("LaunchedEffect(openTaskRequest, load)")
    && tasksEntries.includes("onOpenTaskRequestHandled = TaskOpenRequest::consume")
    && agents.includes("with its page open (`TaskOpenRequest`");
  return {
    ok,
    expected: "TaskOpenRequest set by search, consumed by DuaTasksScreen to open TaskPage",
    actual: ok ? "holds" : "opening a task from search drifted from AGENTS.md",
  };
});

claim("1", "Settings rows are muted cards in groups, with the account rows last", () => {
  const sections = read("app/src/main/java/ai/duagenai/design/feature/settings/ui/SettingsSections.kt");
  const agents = readRules();
  const dir = sections.slice(sections.indexOf("internal fun SettingsDirectory("), sections.indexOf("internal fun RuntimesScreen("));
  const ok = dir.includes("SettingsProfileCard(") && dir.includes("SettingsDuetCard(") && !dir.includes("DuaTextField(")
    && dir.indexOf("settings_delete_account_row") > dir.indexOf("settings_sign_out_row")
    && dir.indexOf("settings_sign_out_row") > dir.indexOf("settings_replay_onboarding_row")
    && !dir.includes("TeamilyShapes.sheet") && !dir.includes("\"Aap is device se sign out")
    && agents.includes("`SettingsDirectory` (`feature/settings/ui/SettingsSections.kt`) draws the profile card and every row");
  return {
    ok,
    expected: "SettingsDirectory draws SettingsProfileCard and SettingsDuetCard groups, Delete Account last, no outlined sheet, no literal subtitle",
    actual: ok ? "holds" : "the Settings groups drifted from AGENTS.md",
  };
});

claim("1", "A memory page has Save and one menu, and the pages Dua writes are read only", () => {
  const page = read("app/src/main/java/ai/duagenai/design/feature/memory/ui/MemoryPageScreen.kt");
  const sheets = read("app/src/main/java/ai/duagenai/design/feature/memory/ui/MemorySheets.kt");
  const agents = readRules();
  const ok = page.includes("DuaSubScreenTopBar(") && page.includes("memory_page_save") && page.includes("memory_page_menu")
    && !page.includes("TeamilySerifFontFamily") && sheets.includes("internal fun memoryActions(")
    && /if \(readOnly\)\s*(?:\{\s*)?MemoryReadOnlyBody\(memory\)/.test(page) && page.includes("internal fun memoryPageSections(")
    && agents.includes("are read, not edited (`MemoryReadOnlyBody`)")
    && agents.includes("A memory page (`MemoryPageScreen` in `feature/memory/ui/MemoryPageScreen.kt`, owner decision 1 Jan 2027) has Back, \"Memory\", a Save pill and a 3-dot button in its bar.");
  return {
    ok,
    expected: "MemoryPageScreen has the sub-screen bar with Save and the memoryActions menu, and MemoryReadOnlyBody for the pages Dua writes",
    actual: ok ? "holds" : "the memory page drifted from AGENTS.md",
  };
});

claim("1", "Next Actions follows Dua-Duet NextActionsDetailScreen", () => {
  const screen = read("app/src/main/java/ai/duagenai/design/feature/nextactions/ui/NextActionsScreen.kt");
  const agents = readRules();
  const ok = screen.includes("DuaIcons.Circle") && screen.includes("next_actions_caught_up")
    && !screen.includes("TeamilySerifFontFamily") && !screen.includes("DuaCard(") && !screen.includes("Checkbox(")
    && agents.includes("Next Actions (`NextActionsScreen` in `feature/nextactions/ui/NextActionsScreen.kt`) follows Dua-Duet `NextActionsDetailScreen`");
  return {
    ok,
    expected: "NextActionsScreen draws Duet muted action cards and the All caught up card, no DuaCard or Checkbox",
    actual: ok ? "holds" : "Next Actions drifted from AGENTS.md",
  };
});

claim("1", "Team templates are Dua-Duet MultiAgentTeamCard cards", () => {
  const catalog = read("app/src/main/java/ai/duagenai/design/feature/agentcatalog/ui/AgentCatalogScreen.kt");
  const agents = readRules();
  const start = catalog.indexOf("private fun TeamTemplateCard(");
  const card = start >= 0 ? catalog.slice(start, catalog.indexOf("private fun TeamAgentStack(")) : "";
  const ok = card.includes("team_roster_toggle_") && card.includes("R.string.team_use_template") && card.includes("MaterialTheme.shapes.extraLarge")
    && !card.includes("DuaCard(") && !card.includes("DuaButton(")
    && catalog.includes("private fun TeamCategoryStrip(") && /TeamCategoryStrip\(\s*categories = categories,/.test(catalog)
    && agents.includes("Above them `TeamCategoryStrip` (Dua-Duet `DepartmentFilterStrip`)")
    && agents.includes("lists team templates as Dua-Duet `MultiAgentTeamCard` cards (`TeamTemplateCard`");
  return {
    ok,
    expected: "TeamTemplateCard is a muted 22dp card with a Use template pill and the roster toggle, no DuaCard or DuaButton",
    actual: ok ? "holds" : "the team card drifted from AGENTS.md",
  };
});

claim("6.19", "A user message is Dua-Duet UserChatBubble and a reply is plain text", () => {
  const chat = read("app/src/main/java/ai/duagenai/design/feature/chat/ui/ChatScreen.kt");
  const bubbles = read("app/src/main/java/ai/duagenai/design/feature/chat/ui/ChatBubbles.kt");
  const home = read("app/src/main/java/ai/duagenai/design/feature/chat/ui/MainChatHome.kt");
  const markdown = read("app/src/main/java/ai/duagenai/design/core/ui/ChatMarkdown.kt");
  const overlays = read("app/src/main/java/ai/duagenai/design/feature/chat/ui/ChatOverlays.kt");
  const agents = readRules();
  const user = bubbles.slice(bubbles.indexOf("internal fun UserBubble("), bubbles.indexOf("internal fun ChatMessageRow("));
  const agent = bubbles.slice(bubbles.indexOf("internal fun AgentBubble("), bubbles.indexOf("private fun MessageFeedbackBar("));
  const ok = bubbles.includes("internal const val USER_PILL_MAX_CHARS = 44") && user.includes("if (shortPill) CircleShape else DuagenAIShapeTokens.chatBubble")
    && !user.includes("DuaIcons.Check") && agent.includes("PlainReply(msg = msg") && !agent.includes("bgSurface")
    && agent.includes("shape = if (marked) DuagenAIShapeTokens.chatBubble else RectangleShape") && agents.includes("A reply is plain text on the canvas")
    && agents.includes("a user message is Duet `UserChatBubble`")
    && bubbles.slice(bubbles.indexOf("internal fun TypingBubble("), bubbles.indexOf("private fun ThoughtCard(")).includes("teamilyPalette().accentText") && !bubbles.includes("DuaTextShimmer(")
    && !bubbles.includes("LinearWavyProgressIndicator(") && !chat.includes("LinearWavyProgressIndicator(")
    && agents.includes("`TypingBubble` is one line with the status in the accent colour")
    && bubbles.includes("private fun ChatActionPill(") && bubbles.includes("tag = \"chat_feedback_copy\"")
    && agents.includes("`MessageFeedbackBar` is Duet's action row")
    && (chat + overlays).split(".chatBarScrim(").length === 4 && overlays.includes("internal val CHAT_BAR_FADE = ") && agents.includes("soft canvas fade (`chatBarScrim`, stops in `CHAT_BAR_FADE`)")
    && chat.includes("solidTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()") && agents.includes("the status bar's own strip is solid (`solidTop`)")
    && read("app/src/main/java/ai/duagenai/design/core/ui/AgentProfileShared.kt").includes("internal fun ChatNamePill(") && agents.includes("The name sits in a glass pill right after Back (`ChatNamePill`")
    && markdown.includes("chatTextParts(block.raw)") && markdown.includes("val body = DuaGenAITextStyles.chatReply")
    && agents.includes("A reply's lists keep their depth (`chatTextParts`")
    && agent.includes("(isLatest || msg.pinned)") && agents.includes("an older message has none, only its pin while it is pinned (`ChatMoreAction`)")
    && home.includes("internal fun ChatStarters(") && chat.includes("ChatStarters(")
    && agents.includes("An empty thread shows `ChatStarters`")
    && /uiState\.isLoadingHistory ->\s*(?:\{\s*)?ListLoadingState\(/.test(chat) && /uiState\.historyLoadFailed ->\s*(?:\{\s*)?ListErrorState\(/.test(chat)
    && agents.includes("`ListErrorState` offers Retry (`reloadHistory`)")
    && read("app/src/main/java/ai/duagenai/design/feature/chat/ui/ChatHistorySync.kt").includes("transcriptStore.addMissedMessages(chatId, enriched)")
    && agents.includes("came after its last one (`addMissedMessages`)")
    && chat.split("LocalGlassSource provides glassSource").length === 3 && chat.includes(".hazeSource(glassSource)")
    && agents.includes("`LocalGlassSource` is given to the two bars only")
    && read("app/src/main/java/ai/duagenai/design/core/ui/ChatBar.kt").includes("visible = hasText && (onAgentModeClick != null || onSkillsClick != null)")
    && agents.includes("in a row above it only while the field holds text")
    && read("app/src/main/java/ai/duagenai/design/core/ui/ChatBar.kt").includes('.testTag("chat_bar_streaming_line")')
    && agents.includes("centred inside the capsule's top (`chat_bar_streaming_line`)");
  return {
    ok,
    expected: "UserBubble is a capsule or 20dp card with no tick; AgentBubble is plain text, an older one with no action row",
    actual: ok ? "holds" : "the chat bubbles drifted from AGENTS.md",
  };
});

claim("1", "New memory page opens in a bottom sheet", () => {
  const memory = read("app/src/main/java/ai/duagenai/design/feature/memory/ui/MemoryScreen.kt");
  const sheets = read("app/src/main/java/ai/duagenai/design/feature/memory/ui/MemorySheets.kt");
  const agents = readRules();
  const ok = sheets.includes("internal fun MemoryCreateSheetContent(")
    && /MemoryCreateSheetContent\(\s*onCancel/.test(memory)
    && !memory.includes("title = { Text(stringResource(R.string.memory_create_title)) }");
  const docs = agents.includes("A new memory page opens in a bottom sheet (`MemoryCreateSheetContent`");
  return {
    ok: ok && docs,
    expected: "MemoryScreen opens MemoryCreateSheetContent in a bottom sheet, documented in AGENTS.md",
    actual: ok && docs ? "holds" : "the new memory page sheet drifted from AGENTS.md",
  };
});

claim("1", "Sign-in screen follows the Dua app design", () => {
  const login = read("app/src/main/java/ai/duagenai/design/feature/login/ui/LoginScreen.kt");
  const agents = readRules();
  const ok = login.includes("\"login_google_button\"") && login.includes("\"login_advanced_toggle\"") && login.includes("\"login_email_button\"")
    && !login.includes("login_email_row")
    && agents.includes("`feature/login/ui/LoginScreen.kt`) follows the Dua app design (22 Dec 2026)");
  return {
    ok,
    expected: "LoginScreen has the Google and email pills and the Advanced toggle, no login_email_row",
    actual: ok ? "holds" : "the sign-in screen drifted from AGENTS.md",
  };
});

claim("1", "a canvas opens as a full page and the Canvases filter sheet uses the Space pills", () => {
  const sheet = read("app/src/main/java/ai/duagenai/design/feature/artifacts/ui/ArtifactFilterSheet.kt");
  const viewer = read("app/src/main/java/ai/duagenai/design/feature/artifacts/ui/ArtifactViewer.kt");
  const agents = readRules();
  const ok = sheet.includes("internal fun FilterSheetContent(") && sheet.includes("SpaceFilterPill(")
    && !sheet.includes("DuaChip(") && sheet.includes("\"artifacts_filter_done\"")
    && agents.includes("(`FilterSheetContent` in `feature/artifacts/ui/ArtifactFilterSheet.kt`) has Type and Made by")
    && viewer.includes("internal fun ArtifactViewer(") && viewer.includes("lockDownArtifactWebView(settings)")
    && agents.includes("(`ArtifactViewer` in `feature/artifacts/ui/ArtifactViewer.kt`)");
  return {
    ok,
    expected: "FilterSheetContent draws SpaceFilterPill pills and artifacts_filter_done, and ArtifactViewer is the locked-down full page",
    actual: ok ? "holds" : "the Canvases filter sheet or the canvas page drifted from docs/SCREENS.md",
  };
});

claim("1", "Channel info takes the Duet ChannelHub hero and cards", () => {
  const info = read("app/src/main/java/ai/duagenai/design/core/ui/ChannelInfoSheet.kt");
  const agents = readRules();
  const ok = info.includes("private fun ChannelInfoSectionTitle(") && info.includes("private fun ChannelInfoCard(")
    && info.includes("\"channel_info_hero\"") && !info.includes("InfoTileShape")
    && agents.includes("Channel info takes the Dua-Duet `ChannelHubScreen` hero");
  return {
    ok,
    expected: "ChannelInfoContent has the hero, ChannelInfoSectionTitle and ChannelInfoCard",
    actual: ok ? "holds" : "channel info drifted from AGENTS.md",
  };
});

claim("1", "a channel's Channel info lists its own tasks", () => {
  const base = "app/src/main/java/ai/duagenai/design/";
  const section = read(base + "feature/tasks/ui/ChannelTasks.kt");
  const ok = section.includes("internal fun ChannelTasksSection(") && section.includes("it.conversationId.equals(channelId")
    && read(base + "nav/DuaGenAINavHost.kt").includes("channelTasks = { channel, onOpenTask -> ChannelTasks(")
    && read(base + "feature/chat/ui/ChatRoute.kt").includes("channelId = welcomeChannel?.id")
    && read(base + "feature/chat/navigation/ChatEntries.kt").includes("channelInfoOpen && navigator.currentKey != DuaNavKey.Tasks")
    && readRules().includes("Above them a channel lists its own tasks (`ChannelTasksSection`");
  return {
    ok,
    expected: "ChannelTasksSection keeps the channel's tasks, the nav host passes it, a chat plan carries the channel's id, and Back from a task returns to Channel info",
    actual: ok ? "holds" : "a channel's own tasks drifted from docs/SCREENS.md",
  };
});

claim("1", "a channel is deleted from its Channel info, after a question", () => {
  const base = "app/src/main/java/ai/duagenai/design/";
  const items = read(base + "core/ui/ChannelInfoItems.kt");
  const ok = items.includes("internal fun DeleteChannelButton(") && items.includes("internal fun DeleteChannelDialog(")
    && read(base + "core/data/ChatChannelsRepository.kt").includes("if (e.status != 404) throw e")
    && read(base + "feature/chat/navigation/ChatEntries.kt").includes("(signedInOverride ?: signedIn) && !channel.everything")
    && readRules().includes("\"Delete channel\" asks first (`DeleteChannelDialog`");
  return {
    ok,
    expected: "DeleteChannelButton asks with DeleteChannelDialog, a 404 counts as deleted, and Everything has no button",
    actual: ok ? "holds" : "deleting a channel drifted from docs/SCREENS.md",
  };
});

claim("1", "Tasks quick-add opens the New task sheet", () => {
  const tasks = read("app/src/main/java/ai/duagenai/design/feature/tasks/ui/DuaTasksScreen.kt");
  const agents = readRules();
  const ok = tasks.includes("internal fun NewTaskSheetContent(") && tasks.includes("internal fun newTaskPrompt(")
    && tasks.includes("\"tasks_new_sheet_button\"")
    && agents.includes("opens the New task sheet (`NewTaskSheetContent`");
  return {
    ok,
    expected: "DuaTasksScreen has the + button, NewTaskSheetContent and newTaskPrompt",
    actual: ok ? "holds" : "the new task sheet drifted from AGENTS.md",
  };
});

claim("6.19", "the hidden demo screens are deleted and only two parts stay hidden", () => {
  const base = "app/src/main/java/ai/duagenai/design/";
  const features = read(base + "core/common/DuaFeatures.kt");
  const keys = read(base + "nav/DuaNavKeys.kt");
  const agent = walkFiles(base + "feature/agentprofile/ui", { exts: [".kt"] }).map(read).join("\n");
  const sections = read(base + "feature/settings/ui/SettingsSections.kt");
  const settings = walkFiles(base + "feature/settings/ui", { exts: [".kt"] }).map(read).join("\n");
  const hidden = (features.match(/var \w+: Boolean = false/g) || []).map((m) => m.split(/[ :]/)[1]).sort().join(",");
  const ok = hidden === "agentKindBadge,mentionPickerEverywhere"
    && !/AgentConnectApp|AgentNewGroup|STORAGE|CONNECTORS|CHANNELS|LANGUAGE|LIVE_SITES|MAIL/.test(keys)
    && !/fun DuaAgent(Mail|Api|LiveSites|ConnectApp|NewGroup)Screen\(/.test(agent)
    && !/fun (ConnectorsScreen|AddConnectorScreen|ChannelsScreen|LanguageScreen)\(/.test(sections)
    && !settings.includes("fun StorageScreen(")
    && readRules().includes("the hidden demo screens are deleted (agent Mail, Agent API, Live Sites, Connect App and New Group;");
  return {
    ok,
    expected: "no demo screens or their nav keys; only mentionPickerEverywhere and agentKindBadge default to false",
    actual: ok ? "holds" : "a demo screen is back, or the hidden flags drifted (" + hidden + ")",
  };
});

claim("6.19", "rule-based suggestions are on and only reach an empty Dua AI chat", () => {
  const base = "app/src/main/java/ai/duagenai/design/";
  const features = read(base + "core/common/DuaFeatures.kt");
  const entries = read(base + "feature/chat/navigation/ChatEntries.kt");
  const home = read(base + "feature/chat/ui/MainChatHome.kt");
  const state = read(base + "feature/chat/ui/ChatUiState.kt");
  const ok = features.includes("var ruleSuggestions: Boolean = true")
    && entries.includes("!DuaFeatures.ruleSuggestions || !isDuaAiConversation")
    && home.includes("ruled.ifEmpty { starters }")
    && state.includes("const val RULE_SUGGESTIONS_MAX = 3")
    && !/generate|stream|Client\(/.test(state.slice(state.indexOf("internal fun ruleSuggestions(")))
    && readRules().includes("`DuaFeatures.ruleSuggestions` defaults to `true`");
  return {
    ok,
    expected: "ruleSuggestions true, gated on Dua AI chats in ChatEntries, starters kept when empty, max 3, no model or network call",
    actual: ok ? "holds" : "rule-based suggestions drifted from docs/DECISIONS.md",
  };
});

claim("6.19", "websiteTile defaults to true and setAll does not clear it", () => {
  const features = read("app/src/main/java/ai/duagenai/design/core/common/DuaFeatures.kt");
  const setAllStart = features.indexOf("private fun setAll");
  const setAll = setAllStart >= 0 ? features.slice(setAllStart) : "";
  const bodyEnd = setAll.indexOf("\n    }");
  const body = bodyEnd > 0 ? setAll.slice(0, bodyEnd) : "";
  const sheets = read("app/src/main/java/ai/duagenai/design/core/ui/QuickActionSheetContent.kt");
  const viewer = read("app/src/main/java/ai/duagenai/design/feature/artifacts/ui/ArtifactsScreen.kt");
  const agents = readRules();
  const ok = features.includes("var websiteTile: Boolean = true")
    && body.includes("mentionPickerEverywhere = shown")
    && !body.includes("websiteTile")
    && sheets.includes("DuaFeatures.websiteTile")
    && agents.includes("`DuaFeatures.websiteTile` defaults to `true`")
    && features.includes("var slidesTile: Boolean = true")
    && !body.includes("slidesTile")
    && sheets.includes("DuaFeatures.slidesTile")
    && agents.includes("`DuaFeatures.slidesTile` defaults to `true`")
    && viewer.includes("settings.javaScriptEnabled = false")
    && viewer.includes("settings.allowFileAccess = false")
    && viewer.includes("settings.allowContentAccess = false");
  return {
    ok,
    expected: "websiteTile true, outside setAll, sheet uses it, viewer keeps JavaScript and file access off",
    actual: ok ? "holds" : "website tile flag, sheet, or viewer safety drifted",
  };
});

claim("6.12", "every font family in res/font is in TeamilyTypography.kt and ships its OFL text", () => {
  const type = read("app/src/main/java/ai/duagenai/design/core/designsystem/TeamilyTypography.kt");
  const fonts = readdirSync(join(ROOT, "app/src/main/res/font")).map((f) => f.replace(/\.ttf$/, ""));
  const missing = fonts.filter((f) => {
    const license = "app/src/main/assets/licenses/" + f.replace(/_[a-z]+$/, "").replaceAll("_", "-") + "-OFL.txt";
    return !type.includes("R.font." + f + ",") || !exists(license) || !read(license).includes("SIL OPEN FONT LICENSE");
  });
  return { ok: fonts.length > 0 && missing.length === 0, expected: "a typography entry and a license per font", actual: missing.join(", ") || fonts.length + " fonts" };
});

claim("6.9", "DuaIcons.kt is the one icon registry, ships the Lucide license and no Material icon is left", () => {
  const license = "app/src/main/assets/licenses/lucide-ISC.txt";
  const registries = grepOccurrences("object DuaIcons {", ["app/src/main/java"]);
  const material = grepOccurrences("androidx.compose.material.icons", ["app/src"]);
  const dependency = read("app/build.gradle.kts").includes("material-icons");
  const ok = registries === 1 && exists(license) && read(license).includes("ISC License") && material === 0 && !dependency;
  return { ok, expected: "1 object DuaIcons, lucide-ISC.txt, 0 Material icon imports, no material-icons dependency", actual: ok ? "holds" : `${registries} registries, ${material} Material icon uses, dependency ${dependency}, or no license text` };
});

const skipped = [
  ["1", '"no backend" (a statement about what the app is, not a file)', "semantic claim, no file to assert on"],
  ["2", "AGP 9 built-in Kotlin support", "a Gradle behaviour, not a file content"],
  ["3", "a build may be impossible where you run", "depends on the machine, not the repo"],
  ["5", "observed branches are feat/<topic> and fix/<topic>", "git history changes with every merge"],
  ["6.11", "themes.xml exists only for the launch window theme", "intent, not a checkable fact"],
  ["6.15", "UI design freeze", "a rule for humans, not a repo fact"],
  ["8", "Done checklist", "a process, not a repo fact"],
  ["10", "why this file replaced the last two", "history narrative"],
];

// ---------------------------------------------------------------------------
// run
// ---------------------------------------------------------------------------

let failed = 0;
let passed = 0;
const failures = [];

for (const c of claims) {
  let result;
  try {
    result = c.fn();
  } catch (err) {
    result = { ok: false, expected: "check runs", actual: `threw: ${err.message}` };
  }
  if (result.skip) {
    if (VERBOSE) console.log(`SKIP  [${c.section}] ${c.text} (${result.skip})`);
    continue;
  }
  if (result.ok) {
    passed += 1;
    if (VERBOSE) console.log(`PASS  [${c.section}] ${c.text}`);
  } else {
    failed += 1;
    failures.push({ c, result });
    console.log(`FAIL  [${c.section}] ${c.text}`);
    console.log(`        expected: ${result.expected}`);
    console.log(`        actual:   ${result.actual}`);
  }
}

console.log("");
console.log(
  `AGENTS.md claims: ${passed} passed, ${failed} failed, ${skipped.length} skipped (not machine-checkable)`,
);

if (VERBOSE) {
  console.log("");
  console.log("Skipped claims, with the reason each cannot be checked:");
  for (const [section, text, reason] of skipped) {
    console.log(`  [${section}] ${text} (${reason})`);
  }
}

if (failed > 0) {
  console.log("");
  console.log("Fix the claim (AGENTS.md or one of the docs/ files), or fix the code, or update this script if the claim itself changed.");
  console.log("Never delete a check to make it pass: that is the drift this script exists to stop.");
  process.exit(1);
}

process.exit(0);
