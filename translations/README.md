# Types Javadoc 翻译目录

每个语言一个子目录，由下面的命令生成（不需要改代码）：

```text
./gradlew run --args="lang add zh_CN"
./gradlew run --args="generate --lang zh_CN"
```

目录结构：

```text
translations/<语言>/
  _ui.yaml                         页面结构标签的翻译
  mindustry/type/Item.yaml         每个类型一个 YAML
  _removed/...                     源中已删除类型的归档
```

翻译时只需要改 YAML 里的 `translation` 值：

- `source`、`sourceHash`、`translationHash` 都由工具维护，不要手动改。
- `translation` 为空表示未翻译，生成时显示英文并标记“未翻译”。
- 只改 `translation` 后重新运行 `generate`，工具会认为这是当前译文。
- Mindustry 源文变化时，旧译文会保留，但生成页面会改用英文并标记“待更新”；把译文改好后重跑 `generate` 即可恢复。
- 源里删掉的字段会移到该类型文件的 `removed` 区；整个类型被删时文件会移到 `_removed/`。以后重新出现会自动恢复。
- `_ui.yaml` 控制 `Types`、`Fields`、`未翻译` 等页面标签；缺译时回退英文。
- 字段按名字排序，文件使用 UTF-8 和 LF，工具只写入发生变化的文件。

也可以用 `./gradlew run --args="lang list"` 查看已有语言。
