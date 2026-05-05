# 管理后台 API

## 登录

**POST** `/api/admin/login`

请求体：

```json
{
  "username": "admin",
  "password": "password"
}
```

成功响应：

```json
{
  "success": true,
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

成功响应：

```json
{
  "success": true,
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
