# Doku_Generator

English | [Chinese](README_zh_CN.md)

Doku_Generator reads a local Mindustry source checkout and writes one Markdown
`TypesPublisher` page for a chosen language. Type and field Javadoc are translated through
per-type YAML files.

## Requirements

- JDK 21
- The latest Mindustry (MDT) source code in a sibling directory of this project
  (default: `../Mindustry`)
- Network access for the first Gradle and Mindustry builds

No Mindustry jar is stored in this repository.

## Build and run

Run from the project root. On Windows use `gradlew.bat` instead of `./gradlew`.

```text
# Add a language: creates translations/<lang>/_ui.yaml and one YAML per type
./gradlew run --args="lang add zh_CN"

# Generate one Markdown page for a language
./gradlew run --args="generate --lang zh_CN"

# Generate English (the default; uses the source Javadoc directly)
./gradlew run --args="generate --lang en"

# Select a source checkout, output file, or prebuilt jar
./gradlew run --args="generate --lang zh_CN --src ../Mindustry --out output/TypesPublisher.zh_CN.md"
./gradlew run --args="generate --lang zh_CN --jar ../Mindustry/desktop/build/libs/Mindustry.jar"

# Write a language page to a chosen directory and file name
./gradlew run --args="generate --lang zh_CN --out-dir ../docs/types --out-name TypesPublisher.zh_CN.md"

# Force the Mindustry jar build
./gradlew run --args="generate --lang zh_CN --rebuild"

# List available languages
./gradlew run --args="lang list"
```

The first Gradle compile builds the Mindustry desktop jar from the sibling source when
`../Mindustry/desktop/build/libs/Mindustry.jar` does not exist. The generator reuses that
jar and rebuilds it when it is older than the Mindustry sources. The tool does not leave
edits in the Mindustry source tree; generated build metadata is restored after jar builds.

### `generate` options

| option | default | meaning |
| --- | --- | --- |
| `--lang <code>` | `en` | page language; `en` uses the English source Javadoc |
| `--src <dir>` | `../Mindustry` | Mindustry repository root or its `core/src` directory |
| `--out <file>` | `output/TypesPublisher.<lang>.md` | full output path; cannot be combined with `--out-dir`/`--out-name` |
| `--out-dir <dir>` | `output` | output directory; created automatically when needed |
| `--out-name <name>` | `TypesPublisher.<lang>.md` | output file name, including extension; must not contain directory separators |
| `--jar <file>` | auto | use an already built Mindustry fat jar and skip the jar build |
| `--rebuild` | off | force the Mindustry jar build |
| `--help` | | show help |

## Output

By default one file is written per run: `output/TypesPublisher.<lang>.md`. Use `--out-dir`
and `--out-name` to choose a target directory and file name; the directory is created when
needed. The default `output/` directory is ignored by git.

- The file header records the Mindustry commit, clean/dirty state, and output language.
- A contents list is followed by one section per type, sorted by type name.
- Each section contains the direct superclass, the class Javadoc, and a field table with
  name, type, default value, and description.
- `--lang en` uses the English source Javadoc and adds no translation markers.
- Other languages fall back to the English source with a visible `*(Untranslated)*` marker
  when no translation exists, or with `*(Needs update)*` when the English source changed
  after the translation was made.
- Structural labels (`Types`, `Fields`, `Untranslated`, and others) come from
  `translations/<lang>/_ui.yaml` and fall back to English when missing.

## Translation files

`translations/<lang>/<package/path>/<Type>.yaml` contains one type:

```yaml
schema: 1
type: "mindustry.type.Item"
doc:
  source: "Base class for all items."
  sourceHash: "sha256:..."
  translation: "Base class for item content."
  translationHash: "sha256:..."
fields:
  health:
    source: "Health value."
    sourceHash: "sha256:..."
    translation: "Health."
    translationHash: "sha256:..."
removed:
  oldField:
    source: "..."
    sourceHash: "..."
    translation: "..."
    translationHash: "..."
```

`_ui.yaml` uses the same source/translation structure for page labels:

```yaml
schema: 1
strings:
  title:
    source: "Types"
    translation: "Type Reference"
```

### Translation workflow

- To add a language, run `lang add <code>`. This creates the language directory, `_ui.yaml`,
  and a YAML file for every current type.
- Edit only the `translation` values in the YAML files. `source`, `sourceHash`, and
  `translationHash` are managed by the tool.
- Leave `translation` empty until a translation is available. On the next `generate`, the
  tool detects the changed translation text and records the current source as its base.
- `sourceHash` is the hash of the source the translation was made from. It is not changed
  when the source changes, which makes outdated translations detectable. Whitespace and
  Javadoc reflowing are ignored when computing it.
- When a field is no longer present in the source, its entry moves to the `removed` map of
  the same YAML file. A type that leaves the source is moved under `<lang>/_removed/`. Both
  are restored if they appear in the source again.
- Files use UTF-8 and LF. Keys are stable (`type` plus field name), and writing is
  deterministic; only files whose content changed are rewritten.
- `lang add <code>` creates the full skeleton in one command. `generate` synchronizes every
  existing language before rendering the requested language, so one run after a Mindustry
  update marks only entries whose source actually changed.

## How it works

- Types are read from `<src>/core/src` with JavaParser. The type set consists of `Content`,
  `Effect`, `Ability`, `BulletType`, `Weapon`, `Weather`, `DrawBlock`, and their subclasses.
  Only type Javadoc and fields are generated; methods are not included.
- Fields are skipped when they are private, static, protected, or final; when they use
  unsupported types such as `Texture` or `Consume`; when they use a generic type other than
  `Seq` or `Set`; when their initializer contains a lambda; or when they are named `id` or
  `lastConfig`.
- Default values prefer runtime values. The tool builds or reuses the Mindustry desktop
  jar, then starts a mock headless bootstrap in a child JVM to instantiate each type and
  read field values. If a type cannot be instantiated, that field's default falls back to
  the source initializer. The child run is cached under `build/cache/`.

## Tests

```text
./gradlew test
```

The test suite covers Javadoc-to-Markdown conversion, type scanning, the field filters,
YAML round-tripping, translation synchronization, and Markdown rendering.
