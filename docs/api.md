# API 文档

## PortalModule 接口

默认服务地址：`http://localhost:8081`

所有响应均使用统一结构：

```json
{
  "success": true,
  "code": 0,
  "message": "success",
  "data": {}
}
```

### 注册

`POST /api/auth/register`

请求体：

```json
{
  "username": "tester",
  "email": "tester@example.com",
  "password": "password123",
  "confirmPassword": "password123",
  "nickname": "tester"
}
```

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "注册成功",
  "data": {
    "token": "jwt-token",
    "tokenType": "Bearer",
    "expiresIn": 7200,
    "user": {
      "id": 1,
      "username": "tester",
      "nickname": "tester",
      "email": "tester@example.com",
      "sex": 0,
      "age": 0,
      "avatar": "",
      "city": "",
      "personalSignature": "",
      "selfIntroduction": ""
    }
  }
}
```

### 登录

`POST /api/auth/login`

请求体：

```json
{
  "account": "tester@example.com",
  "password": "password123",
  "remember": true
}
```

`account` 支持用户名或邮箱。成功响应结构与注册一致。

### 当前登录用户

`GET /api/auth/me`

请求头：

```http
Authorization: Bearer <token>
```

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "success",
  "data": {
    "id": 1,
    "username": "tester",
    "nickname": "tester",
    "email": "tester@example.com",
    "sex": 0,
    "age": 0,
    "avatar": "",
    "city": "",
    "personalSignature": "",
    "selfIntroduction": ""
  }
}
```

### 退出登录

`POST /api/auth/logout`

JWT 为无状态认证，服务端不保存会话；前端收到成功响应后清理本地 token。

### 获取当前用户信息

`GET /api/users/me`

请求头：`Authorization: Bearer <token>`

返回结构与“当前登录用户”一致。

### 更新用户设置

`PATCH /api/users/me/settings`

请求头：`Authorization: Bearer <token>`

请求体（可选字段）：

```json
{
  "nickname": "tester",
  "sex": 0,
  "age": 20,
  "avatar": "https://example.com/avatar.png",
  "city": "Shanghai",
  "personalSignature": "hello",
  "selfIntroduction": "about me"
}
```

成功响应返回更新后的用户信息。

### 修改密码

`PATCH /api/users/me/password`

请求头：`Authorization: Bearer <token>`

请求体：

```json
{
  "currentPassword": "oldPassword",
  "newPassword": "newPassword123",
  "confirmPassword": "newPassword123"
}
```

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "密码已更新",
  "data": null
}
```

### 更新收藏电影

`PUT /api/users/me/favorites/movies`

请求头：`Authorization: Bearer <token>`

请求体：

```json
{
  "ids": [1, 2, 3]
}
```

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "已更新收藏电影",
  "data": null
}
```

### 更新收藏角色

`PUT /api/users/me/favorites/anime-characters`

请求头：`Authorization: Bearer <token>`

请求体：

```json
{
  "ids": [10, 11]
}
```

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "已更新收藏角色",
  "data": null
}
```

### 更新收藏演员

`PUT /api/users/me/favorites/actors`

请求头：`Authorization: Bearer <token>`

请求体：

```json
{
  "ids": [5, 8]
}
```

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "已更新收藏演员",
  "data": null
}
```

### 获取偏好摘要

`GET /api/users/me/preferences`

请求头：`Authorization: Bearer <token>`

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "success",
  "data": {
    "favoriteActors": [],
    "favoriteRoles": [],
    "favoriteMovies": [],
    "favoriteLanguages": [{ "id": 1, "name": "日语", "imageUrl": "" }],
    "cosplayRoles": [{ "id": 1, "name": "夜神月", "source": "死亡笔记", "imageUrl": "" }],
    "customRoles": [
      {
        "id": 3,
        "name": "自定义角色",
        "source": "原创",
        "summary": "角色简介",
        "traits": ["冷静", "聪慧"],
        "imageUrl": ""
      }
    ],
    "customMovies": [
      {
        "id": 5,
        "title": "自定义电影",
        "genre": "剧情",
        "language": "中文",
        "type": "电影",
        "director": "某导演",
        "summary": "剧情简介",
        "year": "2024",
        "imageUrl": ""
      }
    ]
  }
}
```

### 更新偏好摘要

`PUT /api/users/me/preferences`

请求头：`Authorization: Bearer <token>`

请求体：

```json
{
  "favoriteActorIds": [1, 2],
  "favoriteRoleIds": [10, 11],
  "favoriteMovieIds": [3, 4],
  "favoriteLanguages": [{ "name": "国语", "imageUrl": "" }],
  "cosplayRoles": [{ "name": "小樱", "source": "魔卡少女樱", "imageUrl": "" }],
  "customRoles": [
    { "name": "原创角色", "source": "原创", "summary": "角色简介", "traits": ["可爱"], "imageUrl": "" }
  ],
  "customMovies": [
    {
      "title": "原创电影",
      "genre": "奇幻",
      "language": "中文",
      "type": "电影",
      "director": "某导演",
      "summary": "剧情简介",
      "year": "2025",
      "imageUrl": ""
    }
  ]
}
```

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "已更新偏好摘要",
  "data": null
}
```

### 用户公开主页

`GET /api/users/{id}/profile`

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "success",
  "data": {
    "profile": {
      "id": 1,
      "username": "tester",
      "nickname": "tester",
      "sex": 0,
      "age": 0,
      "avatar": "",
      "city": "",
      "personalSignature": "",
      "selfIntroduction": ""
    },
    "preferences": {
      "favoriteActors": [],
      "favoriteRoles": [],
      "favoriteMovies": [],
      "favoriteLanguages": [],
      "cosplayRoles": [],
      "customRoles": [],
      "customMovies": []
    },
    "movieLists": [
      {
        "id": 1,
        "name": "默认片单",
        "items": [
          {
            "id": 100,
            "listId": 1,
            "movie": { "id": 3, "title": "示例电影" },
            "note": ""
          }
        ]
      }
    ]
  }
}
```

### 我的片单列表

`GET /api/users/me/movie-list`

请求头：`Authorization: Bearer <token>`

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "success",
  "data": [
    {
      "id": 1,
      "name": "周末观影",
      "items": [
        {
          "id": 12,
          "listId": 1,
          "note": "收藏理由",
          "movie": {
            "id": 3,
            "title": "示例电影"
          }
        }
      ]
    }
  ]
}
```

### 创建片单

`POST /api/users/me/movie-lists`

请求头：`Authorization: Bearer <token>`

请求体：

```json
{
  "name": "周末观影"
}
```

成功响应：返回新片单（默认空 items）。

### 删除片单

`DELETE /api/users/me/movie-lists/{listId}`

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "片单已删除",
  "data": null
}
```

### 加入片单（向指定片单添加电影）

`POST /api/users/me/movie-list`

请求头：`Authorization: Bearer <token>`

请求体：

```json
{
  "listId": 1,
  "movieId": 3,
  "note": "收藏理由"
}
```

同一片单内不允许重复电影。

### 更新片单记录

`PATCH /api/users/me/movie-list/{itemId}`

请求体：

```json
{
  "note": "更新后的备注"
}
```

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "片单已更新",
  "data": null
}
```

### 移除片单记录

`DELETE /api/users/me/movie-list/{itemId}`

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "已移除片单",
  "data": null
}
```

### 电影列表 / 搜索 / 高级搜索

`GET /api/movies?page=1&size=20&keyword=&genre=&language=&mainType=&releaseYear=`

查询参数（均为可选）：

- `keyword`：按电影标题模糊搜索
- `genre`：按题材模糊筛选
- `language`：按语种模糊筛选
- `mainType`：按主类型（电影/电视剧/动漫）模糊筛选
- `releaseYear`：按上映年份前缀筛选（如 `2025`）

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "success",
  "data": {
    "items": [],
    "total": 0,
    "page": 1,
    "size": 20
  }
}
```

### 电影详情

`GET /api/movies/{id}`

### 最新上映影视 Top 3

`GET /api/movies/latest`

仅返回“今年且已上映”的电影，按上映日期倒序，固定返回 3 条（不包含未来上映）。

### 角色列表 / 搜索

`GET /api/anime-characters?page=1&size=20&keyword=`

`keyword` 为可选，按角色名称模糊搜索。

### 角色详情

`GET /api/anime-characters/{id}`

### 演员列表 / 搜索

`GET /api/actors?page=1&size=20&keyword=`

`keyword` 为可选，按演员名称模糊搜索。

### 演员详情

`GET /api/actors/{id}`

### 用户搜索

`GET /api/users/search?page=1&size=20&keyword=&city=`

查询参数（可选）：

- `keyword`：按用户名、昵称、邮箱模糊搜索
- `city`：按城市模糊筛选

成功响应：

```json
{
  "success": true,
  "code": 0,
  "message": "success",
  "data": {
    "items": [
      {
        "id": 1,
        "username": "tester",
        "nickname": "tester",
        "sex": 0,
        "age": 20,
        "avatar": "",
        "city": "Shanghai",
        "personalSignature": "hello",
        "selfIntroduction": "about me"
      }
    ],
    "total": 1,
    "page": 1,
    "size": 20
  }
}
```

## RecommendationModule 接口

推荐引擎默认监听 `http://localhost:8082`。以下接口沿用统一响应体。业务失败时需查看 `success` 和 `code`，例如非正的 `topK` 会得到 HTTP 200 和业务码 400。

### 获取推荐

`GET /api/recommendations?userId=1&topK=8&type=电影`

| 参数 | 约束 |
|---|---|
| `userId` | 必填整数。找不到用户、用户已注销或关闭个性化时按类型随机推荐 |
| `topK` | 可选正整数，默认 20。非正数返回 `topK must be positive` |
| `type` | 可选。动画优先匹配题材，电视剧排除动画，电影排除前两类。空值不限制类型 |

个性化推荐从最多 200 部未评分、未评论的候选中打分，从前 3K 名中无放回随机抽取最多 K 部。返回顺序可能随刷新变化。候选为空时沿用业务码 500 和 `No candidate movies`。

```json
{
  "success": true,
  "code": 0,
  "message": "success",
  "data": {
    "user_id": 1,
    "top_k": 1,
    "recommendations": [
      {"movie_id": 7, "predicted_rating": 4.12, "title": "示例影片", "movie_tags": "剧情"}
    ]
  }
}
```

示例按 `topK=1` 展示。没有可用训练历史或用户不适用个性化时，响应内另有 `mode` 字段，取值为 `random`，`user_id` 为 -1，`predicted_rating` 固定为 3.0。

### 模型健康检查

`GET /api/health` 返回模型加载状态。已加载时业务码为 0，服务报告未就绪时为 503。健康检查不验证数据库连接。

# 管理后台 API

默认服务地址：`http://localhost:8080`

## 登录

**POST** `/api/admin/login`

请求体：

{
  "username": "admin",
  "password": "password"
}

响应体：

}
  "message": "Login successful",
  "data": {
    "token": "jwt-token",
    "profile": {
      "id": 1,
      "username": "admin",
      "email": "admin@example.com",
      "roles": ["超级管理员"]
    }
  }
}
```

失败响应：

```json
{
  "success": false,
  "message": "Invalid credentials"
}
```

## 获取管理员信息

**GET** `/api/admin/profile`

请求头：

`Authorization: Bearer <token>`

响应体：

{
  "message": "OK",
  "data": {
    "id": 1,
    "username": "admin",
    "email": "admin@example.com",
    "roles": ["超级管理员"]
  }
}
```

## 总览数据

**GET** `/api/admin/overview`

请求头：

`Authorization: Bearer <token>`

成功响应：

```json
{
  "success": true,
  "message": "OK",
  "data": {
    "summary": {
      "movieCount": 120,
      "userCount": 540,
      "actorCount": 64,
      "adminCount": 3
    },
    "movieTypeDistribution": [
      { "label": "电影", "value": 42 },
      { "label": "电视剧", "value": 28 }
    ],
    "userRegistrations": [
      { "label": "2026-05-01", "value": 12 },
      { "label": "2026-05-02", "value": 8 }
    ]
  }
}
```
