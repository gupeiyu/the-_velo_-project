# 电动自行车租赁管理系统 · VELO 图形版

VELO 是面向小型租赁场景的电动自行车租赁项目。它使用 Java、JDBC 和 **Swing 桌面图形界面**，也提供控制台入口。仓库包含源码、构建脚本、SQL、测试和中英文资源。

![VELO 登录界面](docs/screenshots/00-login.png)

界面与业务操作见 [图形界面使用说明](docs/图形界面使用说明.md)。

图形版提供登录页、侧边导航、运营数据卡片、车队分布图、搜索筛选表格、客户/车辆表单、租还车弹窗、账单详情和 TXT 导出。全部业务仍使用原有 JDBC 服务与数据库事务。


## Windows 本机演示

1. 安装 JDK 17+ 和 MariaDB。
2. 使用启动脚本前，从 [Maven Central 下载 MySQL Connector/J 9.4.0](https://repo.maven.apache.org/maven2/com/mysql/mysql-connector-j/9.4.0/mysql-connector-j-9.4.0.jar)，把 JAR 放在项目的 `lib/` 下。使用 IDEA 导入 Maven 项目时，驱动由 Maven 获取。
3. 双击 **启动图形界面.cmd**。默认启用本机自动模式：程序使用本机已安装的 MariaDB，启动仅监听 `127.0.0.1:33087` 的项目专用数据库，首次自动初始化表、管理员和演示数据。首次启动也会从仓库源码构建 `velo-app.jar`。

- 管理员：`admin` / `Admin12345!`
- 演示客户：`alice` / `Demo12345!`

本机数据库保存在项目的 `runtime/database`；自动生成的连接参数保存在 `config/app.properties`，数据库凭据保存在 `runtime/local-state.properties`。后续启动保留数据及用户修改后的密码。没有修改 Windows 服务或其他数据库。已有本机数据库运行时会直接复用，电脑重启后会自动再启动。

首次登录后可以在“账号设置”中修改初始密码。备份业务数据时需同时保留整个 `runtime` 和 `config` 文件夹。不要在数据库运行时移动项目；先运行“停止本机数据库.cmd”。

可通过 `run.cmd --setup-local` 只准备本机数据库，通过 `run.cmd --stop-local` 停止它。需要使用其他端口时编辑 `config/local-database.properties` 中的 `local.port`，并先停止旧实例。

如要连接已有 MySQL，在登录窗口的数据库配置中保存自定义连接，该操作将关闭本机自动模式。也可直接将 `config/local-database.properties` 的 `local.enabled` 设为 `false`，再按后文手动安装步骤操作。

本机自动模式需要 Windows 和已安装的 MariaDB。已有 MySQL 的环境可按下方步骤配置连接。

## 功能

| 模块 | 实现内容 |
|---|---|
| 客户管理 | 新增客户及登录账号、修改姓名/电话/邮箱、查看资料、按编号或姓名搜索 |
| 车辆管理 | 新增/修改车辆、设置每小时租金、按编号/编码/品牌/型号搜索、可租/维护状态切换 |
| 租车 | 选择可用车辆、输入开始时间与计划小时数、记录预计归还时间、防止重复出租 |
| 还车与账单 | 登记归还时间、计算实际时长与费用、生成账单、恢复车辆可用状态 |
| 支付与统计 | 登记待支付/已支付、现金/银行卡/转账、查看实收及待收金额 |
| 历史与角色 | 管理员查看全部订单，客户仅能查看和操作自己的订单 |
| 输入验证 | 必填项、电话、邮箱、金额、日期、时长、重复账号和车辆编码检查 |
| 多语言 | 中文/英文菜单、字段、业务消息和账单；菜单输入 `98` 切换 |

图形版默认启动；命令行加 `--console` 可使用原控制台。支付功能是**人工登记支付结果**，没有接入真实扣款服务。管理员在程序内创建客户账号，客户使用该账号登录。

## 环境

- JDK 17 或更高版本（本次用 JDK 21 编译，目标为 Java 17）。
- MySQL 8.0.16+，使用 InnoDB。另在 MariaDB 11.8 上完成兼容性集成测试。
- 数据库驱动为 MySQL Connector/J 9.4.0，可通过 Maven 安装，或把官方 JAR 放到 `lib/` 后运行脚本。
- Windows 终端使用 UTF-8。`run.cmd` 已设置代码页。

## 使用自己的 MySQL：手动安装步骤

克隆仓库或下载并解压源码，进入项目根目录。使用启动脚本前，按上述方式把 JDBC 驱动放在 `lib/`。推荐在 PowerShell 或 Windows Terminal 操作。

**1. 检查 Java。**

```powershell
java -version
# 如果版本不正确或无输出，设置实际 JDK 路径，例如：
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.12.1'
& "$env:JAVA_HOME\bin\java.exe" -version
```

**2. 创建数据库和数据库账号。**

启动本机 MySQL 服务，编辑 `sql/01-create-database.sql`，将示例密码 `change_this_password` 改为自己的数据库密码。在 MySQL 客户端中执行：

```sql
SOURCE C:/你的项目路径/sql/01-create-database.sql;
```

该脚本仅创建项目数据库与专用账号，不会清空已有数据。如果账号已经存在，需要自行用 `ALTER USER` 设置密码。脚本默认账号适用于本机连接；远程数据库请由数据库管理员配置相应主机权限。

**3. 配置连接。**

```powershell
Copy-Item config/app.properties.example config/app.properties
notepad config/app.properties
```

填写实际 `db.url`、`db.user` 和 `db.password`，并把 `config/local-database.properties` 的 `local.enabled` 改成 `false`。数据库端口默认 3306，数据库名默认 `ebike_rental`。

**4. 初始化、建立管理员、添加可选演示数据。**

```powershell
.\run.cmd --init
.\run.cmd --create-admin
# 按提示输入自定管理员用户名和密码，密码至少 8 位
.\run.cmd --seed
.\run.cmd --check
```

`--init` 可重复执行，但只负责首次建表，不会升级已有表结构。`--create-admin` 仅允许在没有管理员时执行；`--seed` 是可选的演示数据导入，不创建管理员。

**5. 启动。**

```powershell
.\run.cmd
```

在打开的登录窗口中登录刚创建的管理员，或用演示客户 `alice` / `Demo12345!` 登录。演示密码公开，可在“账号设置”中修改；控制台使用菜单 `9`。演示数据包括四辆车，其中一辆为维护状态。程序内编号由数据库生成，操作时以列表显示的编号为准。

## 演示流程

1. 管理员登录 → 客户管理 → 添加客户，创建客户账号；在车辆管理查看或新增车辆。
2. 客户登录 → 可租车辆 → 记下车辆编号 → 租车。
3. 输入开始时间和计划小时数，确认预估费用并输入 `1` 确认。开始时间留空为现在。
4. 在还车菜单中选择自己的租赁编号，输入归还时间并确认，系统生成待支付账单。
5. 在登记支付中选择支付方式并确认；在账单和租赁历史中检查结果。
6. 管理员登录后查看收入统计。

为了快速演示，可以将租出时间设为过去，例如 `2026-11-05 08:00`，归还时间设为 `2026-11-05 09:01`（两者均需早于当前时间，且不得与该车已有租赁重叠）。单价 10 元时计 2 小时，共 20 元。

## 业务规则

- 金额单位为人民币，使用 `BigDecimal` 和 SQL `DECIMAL`。
- 按已开始的整小时数向上取整，最低一小时。例如 1 秒计 1 小时，整 1 小时计 1 小时，1 小时 1 秒计 2 小时。
- 归还时间必须晚于租出时间；开始和归还时间均不得晚于当前时间。手动时间格式为 `yyyy-MM-dd HH:mm`，回车输入当前时间，精确到秒。
- 所有业务时间统一为 `Asia/Shanghai`；数据库使用 `DATETIME` 存储当地时间。
- 计划租赁时长为 1-720 小时，只生成预计归还时间和预估费用，最终按实际时长计费，无单独逾期罚金。
- 车辆单价必须在 0.01-9999.99 元之间，最多两位小数；租出时保存单价快照，后续调价不影响该订单。
- 同一车辆仅允许一笔进行中的订单。租车使用行锁，数据库额外提供唯一约束。
- 维护中/出租中的车辆不能再租；出租中的车辆不能被手动设置为可租或维护。
- 归还车辆、更新订单、生成待支付账单在同一个事务中完成；任何一步失败会回滚。
- 同一订单只能生成一笔支付记录，已归还订单不能重复还车，已支付账单不能重复登记。
- 电话、非空邮箱、用户名和车辆编码均唯一。邮箱可留空。

## 重新编译与测试

```powershell
# 编译；生成 velo-app.jar
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
# 编译并执行无需数据库的单元与多语言检查
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -Tests
```

数据库集成测试只能针对一个**新建的空测试数据库**运行，名称必须以 `ebike_test` 开头。测试会写入测试账号、订单、车辆，并创建一个临时触发器模拟失败；数据库用户需具有建表、触发器权限。不会自动删除数据库，勿使用业务库。

```sql
CREATE DATABASE ebike_test_local CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

```powershell
$env:EBIKE_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/ebike_test_local?characterEncoding=UTF-8&connectionTimeZone=Asia/Shanghai'
$env:EBIKE_TEST_DB_USER = '你的测试数据库用户'
$env:EBIKE_TEST_DB_PASSWORD = '你的测试数据库密码'
& "$env:JAVA_HOME\bin\java.exe" '-Dfile.encoding=UTF-8' -cp 'build/classes;build/test-classes;lib/*' com.ebike.IntegrationTests
```

请先执行 `build.ps1 -Tests` 生成测试类。每次集成测试使用新的空数据库。实际验证范围见 `docs/测试报告.md`。

## Linux / macOS

先按相同步骤创建数据库并配置连接，再执行：

```sh
sh build.sh --tests
sh run.sh --init
sh run.sh --create-admin
sh run.sh --seed
sh run.sh
```

## IntelliJ IDEA / Maven

使用 IDEA 打开 `pom.xml`，选择 JDK 17+，等待 Maven 依赖解析。运行 `com.ebike.Main` 默认打开图形版，`--console` 使用控制台；工作目录设置为项目根目录；首次运行参数设为 `--init`，然后运行 `--create-admin`，最后清空参数运行。

也可以执行 `mvn package` 和 `mvn exec:java`。Maven 需要网络下载构建插件；项目自带的 `build.ps1` / `build.sh` 无此要求。自定义测试入口不是 JUnit，`mvn test` 不会运行这些检查，测试请使用上面的脚本。

## 环境变量覆盖配置

| 环境变量 | 对应配置 | 默认值 |
|---|---|---|
| `EBIKE_DB_URL` | `db.url` | 本机 3306 / ebike_rental |
| `EBIKE_DB_USER` | `db.user` | ebike |
| `EBIKE_DB_PASSWORD` | `db.password` | 空 |
| `EBIKE_LANG` | `app.language` | zh（也支持 en） |

仅在测试或特定环境下调整 JDBC 参数。远程连接请配置数据库 TLS；本项目不自动关闭 TLS，也不自动启用公钥下载。

## 目录

```text
the-_velo_-project/
  src/main/java/com/ebike/   Java 业务源码、DesktopApp 和 UiKit 图形界面
  src/main/resources/       建表 SQL、中英文资源
  src/test/java/com/ebike/   单元与数据库集成测试
  sql/                     数据库及表结构脚本
  config/                  配置示例
  lib/                     脚本使用的 JDBC 驱动目录
  docs/                    设计、需求对照、测试报告
  velo-app.jar             本地构建生成的程序
  build.ps1 / build.sh      构建脚本
  启动图形界面.cmd           图形版入口
  run-console.cmd           控制台入口
  run.cmd / run.sh          启动脚本
  pom.xml                  IDEA/Maven 项目定义
```

## 常见问题

- `java -version` 无输出：检查 `JAVA_HOME`，某些 Windows Java 快捷启动路径可能失效，使用 JDK 内的 `bin/java.exe` 验证。
- 无法连接数据库：确认服务已启动、URL 端口和库名正确、账号有权限。`--init` 不负责创建数据库本身。
- MySQL 报 `Public Key Retrieval is not allowed`：优先为数据库配置 TLS；开发机可按官方连接配置处理本机账号的认证方式，不要将宽松配置用于远程连接。
- 提示缺少表：先运行 SQL 数据库脚本，再执行 `--init`。
- 乱码：使用 Windows Terminal，确认 `chcp 65001`，通过 `run.cmd` 启动。
- IDEA 显示密码输入：IDE 的运行窗口通常没有 `System.console()`，程序会提示密码可见。独立终端中密码默认隐藏。
- 输入日期不合法：日期严格验证，`2026-02-30` 等会被拒绝。
- `--seed` 因重复字段失败：演示数据要求账号 `alice`、电话 `13800000001` 和编码 `EB-001` 至 `EB-004` 可用，失败时整体回滚。

图形界面需要桌面显示环境；纯终端服务器可使用 `--console`。程序无删除客户、删除车辆或真实在线支付功能，这些不在原需求范围内。建表脚本仅用于初始化，已有数据的后续结构升级需要单独迁移。

第三方驱动的来源与许可证见 `THIRD_PARTY_NOTICES.md`。
