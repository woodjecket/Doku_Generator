# Doku_Generator

[English](README.md) | 简体中文

Doku_Generator 读取本地 Mindustry 源代码，为指定语言生成一份 Markdown 格式的
`TypesPublisher` 页面。类型和字段的 Javadoc 通过按类型拆分的 YAML 文件翻译。

## 环境要求

- JDK 21
- 在项目同级目录下自备最新 Mindustry（MDT）源代码（默认路径：`../Mindustry`）
- 首次 Gradle 和 Mindustry 构建需要网络

本仓库不存放 Mindustry jar。

## 构建与运行

请在项目根目录运行。Windows 下把 `./gradlew` 换成 `gradlew.bat`。

```text
# 添加语言：创建 translations/<lang>/_ui.yaml 和每个类型对应的 YAML
./gradlew run --args="lang add zh_CN"

# 为指定语言生成一个 Markdown 页面
./gradlew run --args="generate --lang zh_CN"

# 生成英文版（默认；直接使用源代码中的 Javadoc）
./gradlew run --args="generate --lang en"

# 指定源码目录、输出文件或已构建好的 jar
./gradlew run --args="generate --lang zh_CN --src ../Mindustry --out output/TypesPublisher.zh_CN.md"
./gradlew run --args="generate --lang zh_CN --jar ../Mindustry/desktop/build/libs/Mindustry.jar"

# 将某语言页面输出到指定目录和文件名
./gradlew run --args="generate --lang zh_CN --out-dir ../docs/types --out-name TypesPublisher.zh_CN.md"

# 强制重新构建 Mindustry jar
./gradlew run --args="generate --lang zh_CN --rebuild"

# 查看已有语言
./gradlew run --args="lang list"
```

如果 `../Mindustry/desktop/build/libs/Mindustry.jar` 不存在，第一次 Gradle 编译会自动从同级 Mindustry 源代码构建它。生成器会复用该 jar，并在它早于 Mindustry 源代码时重新构建。工具不会在 Mindustry 源码树中留下修改；构建过程产生的临时元数据会在构建后恢复。

### `generate` 参数

| 参数 | 默认值 | 说明 |
| --- | --- | --- |
| `--lang <code>` | `en` | 页面语言；`en` 直接使用英文源代码 Javadoc |
| `--src <dir>` | `../Mindustry` | Mindustry 仓库根目录或它的 `core/src` 目录 |
| `--out <file>` | `output/TypesPublisher.<lang>.md` | 完整输出路径；不能和 `--out-dir`/`--out-name` 同时使用 |
| `--out-dir <dir>` | `output` | 输出目录；不存在时会自动创建 |
| `--out-name <name>` | `TypesPublisher.<lang>.md` | 输出文件名（包含扩展名）；不能包含目录分隔符 |
| `--jar <file>` | 自动 | 使用已构建好的 Mindustry fat jar，跳过 jar 构建 |
| `--rebuild` | 关闭 | 强制重新构建 Mindustry jar |
| `--help` | | 显示帮助 |

## 输出文件

默认每次运行写入一个文件：`output/TypesPublisher.<lang>.md`。可以使用 `--out-dir` 和 `--out-name` 指定输出目录和文件名，目录不存在时会自动创建。默认的 `output/` 目录已被 git 忽略。

- 文件头记录 Mindustry 的 commit、clean/dirty 状态和输出语言。
- 先是目录，然后按类型名排序，每个类型一节。
- 每节包含直接父类、类型 Javadoc，以及字段表（名称、类型、默认值、说明）。
- `--lang en` 使用英文源代码 Javadoc，不加翻译标记。
- 其他语言在缺少译文时会回退为英文原文并加上可见的 `*(Untranslated)*` 标记；如果英文源文在翻译之后发生了变化，则回退为新的英文原文并加上 `*(Needs update)*` 标记。
- 页面结构标签（`Types`、`Fields`、`Untranslated` 等）来自 `translations/<lang>/_ui.yaml`，缺少时回退为英文。

## 翻译文件

`translations/<lang>/<包路径>/<类型>.yaml` 对应一个类型：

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

`_ui.yaml` 使用相同的 source/translation 结构来翻译页面标签：

```yaml
schema: 1
strings:
  title:
    source: "Types"
    translation: "类型"
```

### 翻译流程

- 添加语言时运行 `lang add <code>`。该命令会创建语言目录、`_ui.yaml` 和当前所有类型的 YAML。
- 只需修改 YAML 中的 `translation` 值；`source`、`sourceHash`、`translationHash` 由工具维护。
- 暂无译文时把 `translation` 留空。下次运行 `generate` 时，工具会识别出翻译文本发生了变化，并记录当前源文作为译文基准。
- `sourceHash` 是译文所依据的源文哈希。源文变化时它不会立刻更新，因此可以检测出过期的译文。计算哈希时会忽略空白和 Javadoc 折行。
- 字段在源文中不存在时，其条目会移动到同一 YAML 的 `removed` 区域；整个类型不存在时，文件会移动到 `<lang>/_removed/`。它们以后重新出现时会自动恢复。
- 文件使用 UTF-8 和 LF。键由类型和字段名组成，保持稳定；写入结果确定，只有内容变化的文件才会被重写。
- `lang add <code>` 可以一次创建完整骨架。`generate` 在渲染目标语言前会同步所有已有语言，因此升级 Mindustry 后运行一次，只会把真正发生变化的条目标记为待更新。

更详细的翻译说明见 [translations/README.md](translations/README.md)。

## 实现说明

- 类型通过 JavaParser 从 `<src>/core/src` 读取。包含 `Content`、`Effect`、`Ability`、`BulletType`、`Weapon`、`Weather`、`DrawBlock` 及其子类。只生成类型 Javadoc 和字段，不生成方法。
- 以下字段会被跳过：private、static、protected 或 final 字段；使用不受支持的类型的字段（如 `Texture`、`Consume`）；除 `Seq`、`Set` 外的泛型类型；初始化表达式含 lambda 的字段；以及名为 `id` 或 `lastConfig` 的字段。
- 默认值优先取运行时值。工具会构建或复用 Mindustry desktop jar，然后在子 JVM 中启动 mock headless 引导，实例化各类型并读取字段值。如果某个类型无法实例化，其字段默认值回退为源代码中的初始化表达式。子进程结果缓存在 `build/cache/`。

## 测试

```text
./gradlew test
```

测试覆盖 Javadoc 到 Markdown 的转换、类型扫描、字段筛选、YAML 往返读写、译文同步以及 Markdown 渲染。
