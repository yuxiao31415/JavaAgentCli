## 1. 核心接口与数据模型

- [x] 1.1 创建 `com.yx.paicli.tools` 包，实现 `ToolParameter` 类（name, type, required, description, 支持序列化为 JSON Schema）
- [x] 1.2 实现 `ToolResult` 类（success, content, errorMessage, 静态工厂方法 success()/error()）
- [x] 1.3 实现 `Tool` 接口（getName, getDescription, getParameters, execute）

## 2. 工具注册中心

- [x] 2.1 创建 `com.yx.paicli.tools.register` 包，实现 `ToolsRegister` Spring Component
- [x] 2.2 实现工具注册方法：`register(Tool)`、`registerAll(List<Tool>)`，含同名工具冲突检测
- [x] 2.3 实现工具查找方法：`getTool(String name)` 返回 `Optional<Tool>`
- [x] 2.4 实现工具列表方法：`listTools()` 返回所有已注册工具
- [x] 2.5 实现 LLM Function Calling 格式导出：`getToolDefinitions()` 返回 JSON 格式的工具定义列表
- [x] 2.6 实现按名称执行工具：`execute(String name, Map<String, Object> args)` 方法
- [x] 2.7 实现 Spring Bean 自动收集：通过 `@Autowired List<Tool>` 自动注册所有 Tool Bean

## 3. 文件工具集

- [x] 3.1 创建 `com.yx.paicli.tools.file` 包，实现 `ReadFileTool`（读取文本文件，支持行数限制）
- [x] 3.2 实现 `WriteFileTool`（创建/覆盖写文件，自动创建父目录）
- [x] 3.3 实现 `EditFileTool`（精确字符串替换，校验唯一匹配）
- [x] 3.4 实现 `DeleteFileTool`（删除指定文件）
- [x] 3.5 实现 `ListDirectoryTool`（列出目录内容，返回文件和子目录名）

## 4. Shell 工具

- [x] 4.1 创建 `com.yx.paicli.tools.shell` 包，实现 `ShellTool`（ProcessBuilder 执行命令，返回 stdout/stderr/exitCode）
- [x] 4.2 实现命令执行超时控制（默认 120 秒，支持自定义）
- [x] 4.3 实现工作目录参数支持
- [x] 4.4 实现危险命令黑名单检查

## 5. 搜索工具集

- [x] 5.1 创建 `com.yx.paicli.tools.search` 包，实现 `GrepTool`（正则搜索文件内容，支持文件类型过滤）
- [x] 5.2 实现 `GlobTool`（Glob 模式匹配文件路径，递归搜索）

## 6. Web 工具

- [x] 6.1 创建 `com.yx.paicli.tools.web` 包，实现 `WebFetchTool`（HTTP GET 请求，复用 OkHttp）
- [x] 6.2 实现请求超时设置（默认 30 秒）和响应内容大小限制

## 7. 代码分析工具

- [x] 7.1 创建 `com.yx.paicli.tools.code` 包，实现 `JavaParseTool`（使用 JavaParser 解析 Java 源文件）
- [x] 7.2 实现类信息提取（类名、包名、方法签名、字段列表）
- [x] 7.3 实现 import 依赖提取

## 8. SQLite 数据库工具

- [x] 8.1 创建 `com.yx.paicli.tools.database` 包，实现 `SqliteQueryTool`（只读模式执行 SELECT 查询）
- [x] 8.2 实现结果集大小限制（默认 1000 行）和结果格式化输出

## 9. 集成与测试

- [x] 9.1 确保所有 Tool 实现标注 `@Component`，Spring 启动时自动注册到 ToolsRegister
- [x] 9.2 编写 ToolsRegister 单元测试（注册、查找、重名冲突、执行）
- [x] 9.3 编写文件工具集单元测试
- [x] 9.4 编写搜索工具集单元测试
- [x] 9.5 验证 `mvn compile` 编译通过，确认模块结构正确
