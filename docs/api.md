# API 文档

## 搜索

### `GET /api/search`

按关键词搜索电影、演员和角色。前端通过 `NodejsFrontend/src/services/searchService.js` 统一调用该接口。

#### Query 参数

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `q` | string | 否 | 搜索关键词。为空时返回空结果。 |
| `type` | string | 否 | 搜索类型：`all`、`movie`、`actor`、`role`。默认 `all`，非法值会按 `all` 处理。 |

#### 成功响应

```json
{
  "success": true,
  "code": "OK",
  "message": "搜索成功",
  "data": {
    "query": "夜樱",
    "type": "all",
    "results": [
      {
        "id": "36172038",
        "type": "movie",
        "title": "夜樱家的大作战 夜桜さんちの大作戦 (2024)",
        "subtitle": "2024 / 动画 / 剧情 / 动作 / 动画 / 日本",
        "description": "高中生朝野太阳因为家人的意外过世而恐惧与他人来往...",
        "imageUrl": "https://img9.doubanio.com/view/photo/s_ratio_poster/public/p2885251016.jpg",
        "targetPath": "/movie/36172038"
      }
    ]
  }
}
```

#### 结果字段

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | string | 结果 ID。电影优先使用豆瓣 subject ID，演员优先使用豆瓣 personage ID，角色优先使用 Anibase character ID。 |
| `type` | string | `movie`、`actor` 或 `role`。 |
| `title` | string | 展示标题。 |
| `subtitle` | string | 年份、类型、来源作品、职业等基础信息。 |
| `description` | string | 简短简介或参与作品摘要。 |
| `imageUrl` | string | 海报、头像或角色图片地址；可能为空。 |
| `targetPath` | string | 前端详情页跳转路径。 |

#### 错误响应

搜索数据文件缺失或无法解析时返回 `503`：

```json
{
  "success": false,
  "code": "SEARCH_DATA_UNAVAILABLE",
  "message": "搜索数据暂时不可用，请稍后再试",
  "data": null
}
```

### `GET /api/search/{type}/{id}`

查询搜索结果对应的真实详情内容。前端详情页通过 `NodejsFrontend/src/services/detailService.js` 调用该接口。

#### Path 参数

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `type` | string | 是 | 详情类型：`movie`、`actor`、`role`。 |
| `id` | string | 是 | 搜索结果返回的 `id`。 |

#### 数据来源

| 类型 | 来源 |
| --- | --- |
| `movie` | `PythonBackend/douban_stories.json` |
| `actor` | 从 `PythonBackend/douban_stories.json` 的 `celebrities` 聚合生成 |
| `role` | `PythonBackend/anime_characters_poetic.json` |

#### 成功响应

```json
{
  "success": true,
  "code": "OK",
  "message": "详情查询成功",
  "data": {
    "id": "36172038",
    "type": "movie",
    "title": "夜樱家的大作战 夜桜さんちの大作戦 (2024)",
    "subtitle": "2024 / 动画 / 剧情 / 动作 / 动画 / 日本",
    "description": "高中生朝野太阳因为家人的意外过世而恐惧与他人来往...",
    "imageUrl": "https://img9.doubanio.com/view/photo/s_ratio_poster/public/p2885251016.jpg",
    "targetPath": "/movie/36172038",
    "sourceUrl": "https://movie.douban.com/subject/36172038/",
    "tags": ["剧情", "动作", "动画"],
    "facts": [
      { "label": "导演", "value": "凑未来" },
      { "label": "语言", "value": "日语" }
    ],
    "relatedMovies": [],
    "relatedActors": [
      {
        "id": "35204440",
        "type": "actor",
        "title": "川岛零士",
        "subtitle": "配音",
        "imageUrl": "https://img2.doubanio.com/view/celebrity/m/public/p1600067272.11.jpg",
        "targetPath": "/actor/35204440"
      }
    ],
    "relatedRoles": []
  }
}
```

#### 详情字段

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | string | 详情 ID，与搜索结果 ID 一致。 |
| `type` | string | `movie`、`actor` 或 `role`。 |
| `title` | string | 详情标题。 |
| `subtitle` | string | 类型、年份、来源作品、参与身份等摘要。 |
| `description` | string | 简介正文。 |
| `imageUrl` | string | 图片地址；可能为空，前端会显示占位图。 |
| `targetPath` | string | 当前详情对应的前端路径。 |
| `sourceUrl` | string | 原始数据来源 URL；可能为空。 |
| `tags` | string[] | 类型、身份等标签。 |
| `facts` | object[] | 基础信息键值对，格式为 `{ "label": "...", "value": "..." }`。 |
| `relatedMovies` | object[] | 相关作品，字段同 `DetailRelation`。 |
| `relatedActors` | object[] | 相关演员，字段同 `DetailRelation`。 |
| `relatedRoles` | object[] | 相关角色，字段同 `DetailRelation`。 |

#### 错误响应

未找到对应 ID 时返回 `404`：

```json
{
  "success": false,
  "code": "SEARCH_DETAIL_NOT_FOUND",
  "message": "未找到对应详情",
  "data": null
}
```

搜索数据文件缺失或无法解析时返回 `503`，错误码仍为 `SEARCH_DATA_UNAVAILABLE`。
