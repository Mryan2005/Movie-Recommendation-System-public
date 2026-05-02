# 错误码文档

## 搜索模块

| HTTP 状态 | 错误码 | 触发场景 | 前端处理 |
| --- | --- | --- | --- |
| `503` | `SEARCH_DATA_UNAVAILABLE` | 后端找不到 `PythonBackend/douban_stories.json`、`PythonBackend/anime_characters_poetic.json`，或数据文件无法解析。 | 展示“搜索数据暂时不可用，请稍后再试”。 |
| `404` | `SEARCH_DETAIL_NOT_FOUND` | 请求 `/api/search/{type}/{id}` 时，指定类型或 ID 没有匹配到电影、演员或角色详情。 | 详情页展示“未找到电影/演员/角色”。 |
| `200` | `OK` | 搜索请求成功，包括关键词为空或结果为空。 | 关键词为空时提示输入关键词；结果为空时提示没有找到相关结果。 |
| 非 `2xx` | `HTTP_<status>` | 前端无法从后端获得成功响应，且响应体没有业务错误码。 | 展示后端消息；没有消息时展示通用搜索失败提示。 |
| `2xx` | `INVALID_SEARCH_RESPONSE` | 前端收到无法解析的 JSON 响应。 | 展示“搜索服务返回了无法解析的数据”。 |
| `2xx` | `INVALID_DETAIL_RESPONSE` | 前端详情页收到无法解析的 JSON 响应。 | 展示“详情服务返回了无法解析的数据”。 |
| 客户端 | `INVALID_DETAIL_REQUEST` | 前端请求详情时缺少类型或 ID，或类型不是 `movie`、`actor`、`role`。 | 详情页展示参数错误提示，不发起无效请求。 |

搜索类型 `type` 只支持 `all`、`movie`、`actor`、`role`。非法类型不会报错，后端会按 `all` 处理并在响应 `data.type` 中返回规范化后的类型。

详情类型只支持 `movie`、`actor`、`role`。详情接口不会按 `all` 兜底，非法类型会返回 `SEARCH_DETAIL_NOT_FOUND`。
