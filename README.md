# Git Note

本地优先的 Android Markdown 笔记应用。笔记以 `.md` 文件保存在应用私有目录 `filesDir/notes/`，支持文件夹分类、Markdown 编辑与预览、全文搜索、自动保存，并可通过 JGit 将笔记仓库同步到 Git 远程仓库（支持 HTTP / HTTPS、自签证书、冲突解决与后台定时同步）。

## 功能特性

### 笔记管理



* 抽屉中展示「全部笔记」与各文件夹，支持文件夹新建、重命名、删除。

* 笔记列表展示标题、正文摘要、修改时间，支持置顶排序与滚动到顶部。

* 长按笔记弹出底部菜单，支持置顶 / 重命名 / 移动 / 删除。

* 重命名笔记时同步更新文件名与正文标题；编辑器保存后标题变化会同步重命名文件。

* 新建笔记后直接进入编辑模式。

### 编辑器



* 三种模式循环切换：**编辑** / **所见所得（左右分栏实时预览）** / **预览**。

* Markdown 快捷工具栏：粗体、斜体、删除线、H1–H3、引用、无序 / 有序 / 任务列表、行内代码、代码块、链接、本地图片、网络图片、表格、分割线；支持拖动排序与显示开关。

* 预览基于 `multiplatform-markdown-renderer`（GFM），支持表格、引用、代码块、任务列表；任务复选框可直接点击切换；文本可长按选择复制。

* 图片：从系统选择器导入图片并复制到笔记根目录下的图片资源目录（默认 `media`），以相对路径引用；支持插入网络图片，Coil 3 加载本地与网络图片。

* 搜索跳转：从搜索结果打开笔记后，高亮全部关键字并滚动到第一处命中位置。

* 自动保存：输入停顿后自动保存（可关闭，延迟 0.5–5 秒可选）；返回、切后台时仍会保存。

* 字体大小：编辑区、预览正文、H1–H6 可独立设置，支持一键恢复默认。

* 图片资源目录名称可配置（仅影响之后新插入的图片）。

### 搜索与全文索引



* Room 3 数据库 `note_index.db` 保存标题与正文索引，文件系统仍是最终数据源，索引可完整重建。

* 使用 `LIKE ... ESCAPE '!'` 查询标题与正文；标题命中优先，其次按最后修改时间倒序。

* 记录标题与正文中的全部命中位置，生成命中摘要片段、命中次数；打开结果后定位到第一处命中行。

* 全文索引设置支持：


  * 自动重建开关；

  * 重建时机：按需（索引缺失或不一致时）/ 启动应用时 / 进入搜索页时；

  * 手动全量重建（事务内整体替换，重建期间不会看到半成品数据）；

  * 索引状态展示：已索引数量、磁盘数量、是否过期、重建中、上次重建时间、最近错误。

### Git 同步



* 使用 JGit 8 操作私有目录中的 Git 仓库，支持 BASIC（账号密码）与 TOKEN（访问令牌）认证。

* 密码 / PAT 使用 Android Keystore 中的 AES-256-GCM 密钥加密后存储，明文不落盘。

* 连接配置：


  * 先测试连接，测试通过后再允许保存；

  * 支持远程分支加载与下拉选择；

  * 「更多设置」默认收起：HTTP / HTTPS 开关、提交人账号、默认 commit 信息、HTTPS 自签证书（粘贴 PEM 或从文件选择 `.pem` / `.crt`）；

  * 自签证书与系统根证书合并信任，保持默认主机名校验，不做信任所有证书的降级；

  * 切换分支前二次确认，确认后移除 `.git` 并按新分支重新初始化（笔记文件保留）。

* 提交流程：本地提交 → fetch → merge（快进或三方合并）→ push；push 被拒时再 fetch/merge 一次，不强制推送。

* 提交身份：提交人账号为空时回退为邮箱。

* 冲突与特殊情况：


  * 文本冲突可在编辑器中打开处理；二进制冲突、删除冲突需选择保留本地或远端；

  * 冲突页展示剩余数量、「放弃合并」「完成合并并推送」，操作后返回列表刷新；

  * 本地与远端历史无关时等待用户选择「采用远端版本」或「以本地为准」；

  * 保存并同步首次产生冲突时，用冲突解决页替换连接配置页。

* 后台同步：WorkManager 周期任务，间隔 15 分钟 / 30 分钟 / 1 小时 / 3 小时 / 6 小时 / 12 小时 / 24 小时可选，支持仅 Wi-Fi / 任意网络；存在未解决冲突、历史无关待选择或合并进行中时自动跳过；网络或凭据错误按指数退避重试。

* 笔记保存与 Git 同步共享 `RepoLock` 互斥锁；笔记写入采用「同目录临时文件 + 原子 rename」，避免同步读到写了一半的文件。

* 页面拆分：Git 连接配置页、Git 同步状态页、冲突解决页独立；Git 同步页状态卡展示分支、地址、账号、上次同步、自签证书等信息，以及后台同步规则入口与摘要。

### 设置与关于



* 设置页分组：**同步**（Git 配置卡片：分支 / 地址 / 账号 / 编辑 / 断开 Git）、**编辑**（工具栏、字体大小、自动保存、图片资源目录）、**索引**（全文索引）、**关于**。

* 关于弹窗展示应用名称、版本号、包名、SDK 版本、功能说明、技术栈与存储位置。

* 自适应桌面图标：深蓝渐变背景 + 白色线条文档分支图标，支持圆角 / 圆形与 Android 13+ 主题图标。

## 技术栈



| 类别          | 选型                                                     |
| ----------- | ------------------------------------------------------ |
| 语言          | Kotlin 2.5.0                                           |
| 构建          | Android Gradle Plugin 9.5.0、KSP 2.3.12                 |
| SDK         | minSdk 29、targetSdk / compileSdk 37                    |
| UI          | Jetpack Compose（BOM 2026.09.00）、Material 3             |
| 导航          | Navigation 3 1.2.0（类型安全 `@Serializable` 路由）            |
| 依赖注入        | Koin 4.2.2（含 Compose / ViewModel / Navigation 3 集成）    |
| 本地存储        | 应用私有目录 Markdown 文件 + SharedPreferences                 |
| 搜索索引        | Room 3 3.0.3（KSP 生成）                                   |
| Git         | JGit 8.0.0                                             |
| 后台任务        | WorkManager 2.10.0                                     |
| Markdown 预览 | multiplatform-markdown-renderer 0.46.0（M3、Coil 3 扩展）   |
| 图片加载        | Coil 3.7.0                                             |
| 工具栏排序       | reorderable 3.1.0                                      |
| 序列化 / 协程    | kotlinx.serialization 1.11.0、kotlinx.coroutines 1.10.2 |

## 项目结构



```
app/src/main/java/com/git/note/
├── MainActivity.kt              # 单 Activity，edge-to-edge，挂载 AppRoute
├── MainApplication.kt           # 启动 Koin、应用后台同步策略、初始化全文索引
├── data/
│   ├── NoteRepository.kt        # Markdown 文件仓库：文件夹与笔记增删改查、原子写入
│   ├── NoteIndexRepository.kt   # 文件与 Room 索引同步、重建、搜索与摘要
│   ├── NoteModels.kt            # Note / NoteFolder
│   ├── NoteSearchModels.kt      # 搜索结果、摘要、索引状态、命中位置计算
│   ├── NoteImageStore.kt        # 本机图片导入与相对路径解析
│   ├── NotePreview.kt / NoteTitle.kt
│   ├── EditorPreferences.kt     # 编辑器偏好持久化
│   ├── EditorSettings.kt        # 字号、自动保存、图片目录等设置模型
│   ├── NotePinPreferences.kt / SearchIndexPreferences.kt
│   ├── local/                   # Room 3：NoteDatabase、NoteDao、NoteEntity
│   ├── sync/                    # SyncSchedulePreferences、SyncWorker、SyncScheduler
│   └── git/                     # JGit 封装与同步编排：GitManager、GitSyncManager、
│                                # GitModels、GitPreferences、GitTlsTrust
├── di/                          # Koin 模块：AppModule、ViewModelModule、NavigationModule
├── navigation/AppNavigator.kt   # Navigation3 返回栈、navigateTo / navigateBack / replaceCurrent
└── ui/
    ├── theme/                   # Material 3 主题、颜色、字体
    └── screen/
        ├── app/                 # 根级页面与 Koin entryProvider
        ├── notes/               # 笔记列表、抽屉、置顶/重命名/移动/删除弹窗
        ├── editor/              # 编辑器、Markdown 工具栏、预览
        ├── search/              # 搜索页
        ├── settings/            # 设置页及设置项弹窗
        ├── toolbar/             # 工具栏配置页
        ├── font/                # 字号设置页
        ├── index/               # 全文索引设置页
        └── git/
            ├── config/          # Git 连接配置页
            ├── settings/        # Git 同步状态页
            ├── conflict/        # 冲突解决页
            └── components/      # 后台同步规则弹窗
```

每个页面按统一分层组织：



* `*Contract.kt`：类型安全路由、`State`、`Actions`

* `*ViewModel.kt`：读取数据仓库并生成状态、处理业务动作

* `*Coordinator.kt`：把 `Actions` 绑定到 ViewModel 与导航

* `*Route.kt`：收集状态并组装 Coordinator

* `*Screen.kt`：纯 Compose UI，只接收 `State` 和 `Actions`

## 数据与同步设计

### 本地存储



```
filesDir/
└── notes/                       # 笔记仓库根目录（同时是 Git 工作区）
    ├── 未命名笔记.md
    ├── 工作/
    │   └── 周报.md
    ├── media/                   # 默认图片资源目录（可配置名称）
    └── .git/                    # Git 元数据
```



* 配置文件保存在各模块的 SharedPreferences 中，并通过 `StateFlow` 暴露给界面。

* Git 密码 / 访问令牌加密后存储，密钥位于 Android Keystore；若密钥丢失（如备份恢复到新设备），需要重新输入密钥。

### Git 同步流程



```
保存本地更改（提交） → fetch → merge（快进 / 三方合并）
  ├─ 历史无关 → 等待用户选择「采用远端版本」或「以本地为准」
  ├─ 合并冲突 → 进入 CONFLICT 阶段，等待用户在冲突页处理
  └─ 合并成功 → push（被拒时最多再 fetch/merge 一次，不强制推送）
```

`GitSyncManager` 统一通过 `statusFlow` 暴露同步阶段、领先 / 落后提交数、冲突列表、最近同步时间、错误信息等状态，供笔记列表顶栏、设置页卡片和 Git 同步页共同使用。

## 构建与运行

### 环境要求



* Android Studio（支持 AGP 9.5.0 与 compileSdk 37）

* JDK 25（本项目构建环境使用 `D:\Program Files\jdk-25.0.2`）

* Android SDK Platform 37，并配置 `local.properties` 中的 `sdk.dir`

### 常用命令

Windows：



```
# 构建 Debug APK
.\gradlew.bat :app:assembleDebug --console=plain

# 运行 JVM 单元测试
.\gradlew.bat :app:testDebugUnitTest --console=plain

# 如遇增量构建异常 NoSuchFileException ... dexBuilderDebug\out\com
.\gradlew.bat :app:assembleDebug --console=plain --no-configuration-cache
```

macOS / Linux：



```
./gradlew :app:assembleDebug --console=plain
./gradlew :app:testDebugUnitTest --console=plain
```

Debug APK 输出路径：`app/build/outputs/apk/debug/app-debug.apk`。

也可以直接用 Android Studio 打开项目根目录并运行 `app` 配置。

## 测试

`app/src/test/java/com/git/note/` 下包含 JVM 单元测试：



* `NoteSearchModelsTest`：关键字命中位置、摘要与边界情况

* `NotePreviewTest`：列表预览文本生成

* `GitManagerTest`：基于临时仓库与本地裸仓库验证初始化、提交、合并、推送等 Git 流程

* `ExampleUnitTest`：基础示例测试

`app/src/androidTest/` 中包含基础仪器测试示例。

## 开发约定



* 新页面遵循 `Contract / ViewModel / Coordinator / Route / Screen` 结构，并在 `di/ViewModelModule.kt` 与 `di/NavigationModule.kt` 中注册；页面组件不直接操作导航，由 Coordinator 注入跳转回调。

* 笔记保存、重命名、移动、删除等写操作与 Git 同步共享 `RepoLock`；保存笔记使用临时文件 + 原子重命名。

* 文件系统是笔记的最终数据源；搜索索引失败不应影响文件操作，索引异常可通过全量重建恢复。

* Git 同步不得使用强制推送；冲突与历史无关状态必须保留并等待用户明确选择。

* 设置项通过 SharedPreferences + `StateFlow` 持久化与分发，界面修改即时生效。

## 已知边界



* 笔记仅存放在应用私有存储中，暂未提供外部目录导入 / 导出或系统文件选择器迁移。

* Git 仅支持单分支同步与 HTTP Basic / PAT HTTP 认证，不包含 SSH。

* 搜索使用 `LIKE` 模糊匹配（不区分大小写），适用于当前本地笔记规模，不提供分词或相关性排序。

* 桌面图标前景使用单张 `drawable-nodpi/ic_launcher_foreground.png`，Android 会按实际显示尺寸缩放。