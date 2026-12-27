# Doku_Generator

A small command-line tool that generates a Markdown `TypesPublisher` page from a local
[Mindustry](https://github.com/Anuken/Mindustry) source checkout, with per-type, per-language
YAML translations for the type and field Javadoc.

The legacy MediaWiki publishers are still kept compiling in `dokugen.publisher`, but they
no longer upload anything; the new Types pipeline is the only CLI path.

## Requirements

- JDK 21 (the project is compiled with a Java 21 toolchain; Gradle wrapper 9.3.1)
- The latest Mindustry (MDT) source code prepared in a sibling directory of this project (default: `../Mindustry`). 请在项目同级目录下自备最新 Mindustry（MDT）源代码。
- Network access on the first automatic Mindustry jar build (Gradle dependencies)

## Commands

Run from the project root. On Windows use `gradlew.bat` instead of `./gradlew`.

```text
# Add a language: creates translations/<lang>/_ui.yaml plus one YAML for every type
./gradlew run --args="lang add zh_CN"

# Generate the single Markdown page for a language
./gradlew run --args="generate --lang zh_CN"

# Generate English (default; no markers, no translation files needed)
./gradlew run --args="generate --lang en"

# Select another source checkout / output file / prebuilt jar
./gradlew run --args="generate --lang zh_CN --src ../Mindustry --out output/TypesPublisher.zh_CN.md"
./gradlew run --args="generate --lang zh_CN --jar ../Mindustry/desktop/build/libs/Mindustry.jar"

# Force the Mindustry Gradle build even when the existing jar looks current
./gradlew run --args="generate --lang zh_CN --rebuild"

# List known languages
./gradlew run --args="lang list"
```

`generate` options:

| option | default | meaning |
| --- | --- | --- |
| `--lang <code>` | `en` | page language; `en` always uses the English source Javadoc |
| `--src <dir>` | `../Mindustry` | Mindustry repository root or its `core/src` directory |
| `--out <file>` | `output/TypesPublisher.<lang>.md` | Markdown output file |
| `--jar <file>` | auto | use an already built Mindustry fat jar and skip Gradle |
| `--rebuild` | off | force the automatic Mindustry jar build |
| `--help` | | show help |

The Mindustry jar is rebuilt automatically when it is missing or older than the checked-in
sources. If `../Mindustry/desktop/build/libs/Mindustry.jar` does not exist yet, the first
Gradle compile builds it from the sibling source automatically (`prepareMindustryJar`). The
build is incremental, so later runs are usually fast. The generator itself does not edit
Mindustry sources. Mindustry's annotation processor normally updates
`annotations/src/main/resources/classids.properties` during a build; both the Gradle
bootstrap and the runtime extractor snapshot and restore that build-generated change (the
runtime extractor also restores other tracked files that became newly dirty in a git
checkout) after Gradle finishes.

## Generated Markdown

One file per run: `output/TypesPublisher.<lang>.md`. The `output/` directory is ignored by git.

- Top comment records the Mindustry commit and clean/dirty state and the output language.
- Contents list, then one section per type, sorted by type name.
- Each section has the direct superclass, the class Javadoc, and a field table
  (`name`, `type`, `default`, `description`).
- `--lang en` uses the English source Javadoc and adds no fallback markers.
- For other languages, a missing translation falls back to the English source with a visible
  `*(Untranslated)*`-style marker. If the English source changed after the translation was
  made, the page falls back to the new English text and marks it `*(Needs update)*`.
- Structural labels (`Types`, `Fields`, `Untranslated`, ...) come from
  `translations/<lang>/_ui.yaml`; missing labels fall back to English.

## Translation files

`translations/<lang>/<package/path>/<Type>.yaml` is one type per file:

```yaml
schema: 1
type: "mindustry.type.Item"
doc:
  source: "Base class for all items."
  sourceHash: "sha256:..."
  translation: "所有物品的基类。"
  translationHash: "sha256:..."
fields:
  health:
    source: "Health value."
    sourceHash: "sha256:..."
    translation: "生命值"
    translationHash: "sha256:..."
removed:
  oldField:
    source: "..."
    sourceHash: "..."
    translation: "..."
    translationHash: "..."
```

For translators:

- Only edit a `translation` value. Leave `source`, `sourceHash`, and `translationHash` alone.
- Leave `translation` empty until you have a translation. On the next `generate`, the tool
  sees the changed translation text, records `translationHash`, and updates `sourceHash` so
  the new translation is shown as current.
- `source` and `sourceHash` are maintained by the tool. `sourceHash` is the hash of the
  source the translation was made from; it is not bumped when the source changes, which is
  what makes outdated translations detectable. `sourceHash` is computed from normalized raw
  Javadoc text (whitespace/reflowing is ignored).
- If a field is removed from the source, its entry moves to `removed` in the same file and
  is restored if the field comes back. If a whole type is removed, its file moves under
  `<lang>/_removed/` and is restored the same way.
- Files use UTF-8 and LF. Keys are stable (`type` + field name), so fields can be added or
  removed without line-alignment problems. Writing is deterministic and only rewrites files
  whose content changed.

`_ui.yaml` has the same small source/translation structure for labels:

```yaml
schema: 1
strings:
  title:
    source: "Types"
    translation: "类型"
```

`lang add <code>` creates the language directory, `_ui.yaml`, and all current type files in
one command. `generate` synchronizes every existing language before rendering the requested
one, so one run after a Mindustry upgrade updates all translation bases and marks only the
entries that actually changed.

See [`translations/README.md`](translations/README.md) for a short translator-oriented guide
(in Chinese).

## How defaults and types are found

- Types are read from `<src>/core/src` with JavaParser. The scope is the old TypesPublisher
  scope: `Content`, `Effect`, `Ability`, `BulletType`, `Weapon`, `Weather`, `DrawBlock` and
  their subclasses. Only type Javadoc and fields are generated (no methods).
- The old field filters are preserved: private/static/protected/final fields, unsupported
  field types, generic types other than `Seq`/`Set`, lambda initializers, and `id`/`lastConfig`
  are skipped.
- Field defaults prefer the runtime value. The tool builds/reuses the Mindustry desktop fat
  jar and runs a mock headless bootstrap in a child JVM to instantiate each type and read
  field values. If a type cannot be instantiated, that field's default falls back to the
  source initializer. The child run is cached under `build/cache/`.

## Legacy code

- Wiki upload/update code and jwiki/okhttp usage are removed.
- Blocks/Items/Liquids/Units/Statuses/Map publishers keep their MediaWiki text-generation
  methods and still compile, but their `publish()` methods no longer upload or write to a
  wiki. They are not called by the new CLI.
- The old `locale/*.properties` files were generated wiki text, not translation data, and
  have been removed.
- No Mindustry jar is stored in this repository. The legacy classes and the runtime extractor
  compile against the jar produced from the sibling Mindustry source; if that jar is missing,
  `prepareMindustryJar` builds it during Gradle compilation. The Types scanner and renderer do
  not use Mindustry classes at compile time.

## Tests

```text
./gradlew test
```

The tests cover Javadoc-to-Markdown conversion, type scanning and the legacy field rules,
YAML round-tripping, translation sync/stale/archive behavior, and Markdown rendering.
