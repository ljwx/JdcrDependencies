# JDCR 依赖目录

新应用从 [KMP 目录](kmp/gradle/jdcr.versions.toml) 选择模块，按 [接入与验证](kmp/README.md) 配置。目录锁定在一次本地构建的 SDK 版本。KMP 目录仅维护 JDCR 坐标，应用自行管理 Kotlin、插件和第三方库。

根目录的 `gradle/libs.versions.toml` 与 `versionCatalog` 发布保留给旧 Android 工程。旧版包含单模块坐标及 SNAPSHOT，不能与新版权限、DevBase 混用。新工程不必引入旧目录或添加全局替换规则。

## 维护边界

这里管理版本与消费验证。如何接入、哪些组合已验证，以及怎样从独立分支构建，集中在 [KMP 接入与验证](kmp/README.md#为什么保留四种组合)。公共设计约束见 `JdcrDevelopBase/docs/公共规范/SDK库设计规范.md`，具体 API 行为以对应库的 Wiki、源码和测试为准。更新时同时保留前一批制品、版本目录和必要的数据备份。
