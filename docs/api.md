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
