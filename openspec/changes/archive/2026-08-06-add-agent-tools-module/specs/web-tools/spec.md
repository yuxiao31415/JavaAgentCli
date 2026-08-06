## Purpose

提供 Web 请求能力，使 Agent 能够通过 HTTP 协议获取外部网页和 API 内容。

## ADDED Requirements

### Requirement: HTTP GET 请求
系统 SHALL 提供 HTTP GET 请求工具。该工具接受 URL 作为输入参数，发送 GET 请求并返回响应内容、状态码和响应头。

#### Scenario: 成功获取网页内容
- **WHEN** Agent 请求获取一个可访问的 URL
- **THEN** 系统返回该 URL 的响应内容、200 状态码和响应头信息

#### Scenario: 请求失败的 URL
- **WHEN** Agent 请求获取一个返回错误状态码的 URL（如 404）
- **THEN** 系统返回对应的错误状态码和响应内容

#### Scenario: 请求不可达的 URL
- **WHEN** Agent 请求一个无法连接的 URL
- **THEN** 系统返回连接失败的错误信息

### Requirement: HTTP 请求超时
系统 SHALL 支持 HTTP 请求超时设置，默认超时时间 SHALL 为合理值（如 30 秒）。

#### Scenario: 请求超时
- **WHEN** HTTP 请求在超时时间内未收到响应
- **THEN** 系统返回请求超时错误信息

### Requirement: 响应大小限制
系统 SHALL 限制返回的响应内容大小，防止过大的响应内容消耗过多资源。

#### Scenario: 响应内容超过限制
- **WHEN** 响应内容大小超过系统设定的限制
- **THEN** 系统截断响应内容并附带截断提示
