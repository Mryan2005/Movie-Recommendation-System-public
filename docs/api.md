# API 文档

## PortalModule 认证接口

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