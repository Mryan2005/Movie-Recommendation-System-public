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

### 电影列表

`GET /api/movies?page=1&size=20`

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

### 角色列表

`GET /api/anime-characters?page=1&size=20`

### 角色详情

`GET /api/anime-characters/{id}`

### 演员列表

`GET /api/actors?page=1&size=20`

### 演员详情

`GET /api/actors/{id}`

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
