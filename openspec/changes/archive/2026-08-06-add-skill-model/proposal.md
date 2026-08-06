## Why

当前 paicli 的工具系统和对话能力是"硬编码"的——每个工具需要编写 Java 类、实现 Tool 接口、注册到 Spring 容器。用户无法在不修改源码的情况下扩展 Agent 的能力。Skill 模块将提供一套可复用的指令包系统：通过 Markdown 文件定义技能（包含提示词、参数、触发条件等），Agent 可以在运行时动态加载和执行这些技能，实现"即插即用"的能力扩展。

## What Changes

- 新增 `com.yx.paicli.skill` 包，包含 Skill 模块的完整实现
- 定义 Skill 文件规范（基于 Markdown + YAML frontmatter），支持参数、触发条件、依赖声明
- 实现 `SkillLoader`：从文件系统扫描并解析 `.md` 技能文件，构建 `Skill` 对象
- 实现 `SkillRegistry`：技能注册中心，管理已加载技能的生命周期，支持按名称/触发词查找
- 实现 `SkillExecutor`：技能执行引擎，负责解析技能指令、替换参数、注入上下文
- 设计 `skills/` 文件夹结构，支持分类子目录、嵌套引用、资源文件
- 提供 `Skill` 数据模型：名称、描述、触发词、参数定义、指令模板、依赖技能
- 预置若干示例技能文件，验证模块可用性
- 与现有 `ToolsRegister` 和 `ConversationManager` 集成，使技能可以调用工具并在对话中执行

## Capabilities

### New Capabilities

- `skill-definition`: Skill 文件格式规范，定义 Skill 的 Markdown 文件结构（YAML frontmatter + 指令正文），支持名称、描述、参数、触发词等元数据
- `skill-loading`: Skill 文件扫描与加载，从 `skills/` 目录递归扫描 `.md` 文件，解析 YAML frontmatter，构建 Skill 内存对象
- `skill-registry`: 技能注册中心，管理 Skill 的注册、查找、列表，支持 Spring Bean 自动装配
- `skill-execution`: 技能执行引擎，根据技能名称查找并执行技能，支持参数替换（`{{param}}`）和上下文注入

### Modified Capabilities

<!-- 无现有 spec 需要修改 -->

## Impact

- **新增包**: `com.yx.paicli.skill` — Skill 数据模型、加载器、注册中心、执行器
- **新增目录**: `skills/` — 技能文件存放根目录（项目根路径下），支持分类子目录
- **集成点**: `ToolsRegister` — Skill 执行时可调用已注册工具；`ConversationManager` — Skill 可与对话上下文交互
- **依赖**: 新增 `snakeyaml`（Spring Boot 已传递引入）用于 YAML frontmatter 解析；无需额外 Maven 依赖
