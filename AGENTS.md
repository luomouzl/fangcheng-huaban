# 给 AI 编码助手的规则

- 先完整阅读 DESIGN.md，它是唯一的设计规范，所有实现必须遵守；有冲突以 DESIGN.md 为准。
- 本机没有 Android SDK / Gradle，**不能本地编译**。编译在 GitHub Actions（.github/workflows/build.yml）上完成。
  所以写代码时要格外小心：import 写全、API 用 Compose BOM 2024.10.01 / Material3 1.3.x 中确实存在的、Kotlin 2.0.21 语法。
- 不要修改 .github/workflows/build.yml，不要添加 gradle wrapper。
- 不要提交 app/release.jks 以外的签名文件；不要联网获取依赖以外的任何东西。
- 文件编码 UTF-8（无 BOM），换行 LF。
