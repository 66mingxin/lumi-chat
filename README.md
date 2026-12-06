# 微光 Lumi · 聊天交友 App

一套**可运行**的聊天交友产品原型，包含 Android 原生客户端、Node 服务端和手机壳形态的 Web 预览端。

不是 UI 稿：消息走真实 WebSocket，图片视频真实上传落到磁盘，两个账号可以互相收发。

![预览](preview.png)

---

## 1. 30 秒跑起来

### Windows（推荐）

1. 安装 [Node.js 22 LTS](https://nodejs.org/zh-cn)（一路下一步即可）
2. 双击根目录的 **`start.bat`**
3. 浏览器自动打开 `http://localhost:3000`，点击「林小满」直接进入

### macOS / Linux

```bash
cd lumi-chat/server
node --no-warnings server.js
```

> 服务端零依赖，不需要 `npm install`。唯一要求是 Node ≥ 22.5（使用内置 `node:sqlite`）。

### 体验双人聊天

在 Web 页面左侧点 **「打开第二台设备（双端互聊）」**，会新开一个窗口并自动登录「陈屿」。
左边发消息，右边不刷新就能收到。

### 演示账号

| 手机号 | 昵称 | 密码 |
| --- | --- | --- |
| 13800000001 | 林小满 | 123456 |
| 13800000002 | 陈屿 | 123456 |
| 13800000003 | Aki | 123456 |
| 13800000004 | 老周 | 123456 |
| 13800000005 | 苏喂喂 | 123456 |
| 13800000006 ~ 10 | 沈知意 / Kaito / 小鹿 / 阿哲 / Momo | 123456 |

---

## 2. 已经实现了什么

| 能力 | 状态 | 说明 |
| --- | --- | --- |
| 手机号注册 / 登录 | ✅ | 密码 scrypt 加盐哈希，JWT 有效期 30 天 |
| 登录态保持 | ✅ | Web 用 localStorage，Android 用 SharedPreferences |
| 单聊 | ✅ | 自动复用同一会话，不会重复建会话 |
| 群聊 | ✅ | 建群、拉人、群内显示发送者昵称 |
| 文字消息 | ✅ | 乐观发送、发送中状态、失败回滚 |
| 图片消息 | ✅ | 压缩到 1280px 再上传，气泡内按原比例显示，点击放大 |
| 视频消息 | ✅ | 上传后气泡内显示播放按钮，点击调用系统播放器 |
| 实时推送 | ✅ | WebSocket + 心跳 + 断线自动重连（指数退避） |
| 未读数 | ✅ | 会话列表红点、底部 Tab 角标，进入会话自动清零 |
| 在线状态 | ✅ | 连接/断开实时广播给好友，头像带绿点 |
| 正在输入 | ✅ | 输入时推送 typing，1.8 秒后自动消失 |
| 好友管理 | ✅ | 搜索昵称/手机号、添加、发起会话 |
| 推荐好友 | ✅ | 「发现」页随机推荐非好友用户 |
| 资料编辑 | ✅ | 昵称、个性签名 |
| 消息分页 | ✅ | 接口支持 `beforeId` + `limit` 游标分页 |
| 已读回执 | ⚠️ | 服务端已广播 `read` 事件，UI 暂未展示「已读」 |
| 消息撤回 / 删除 | ❌ | 表结构已留 `type` 扩展位 |
| 语音消息 | ❌ | 需要接入录音 + 音频上传 |
| 朋友圈 / 动态 | ❌ | 独立模块，工作量大 |
| 音视频通话 | ❌ | 需要 WebRTC + 信令 + TURN 服务器 |
| 离线推送 | ❌ | 需要接入厂商推送（小米/华为/APNs）或 FCM |
| 端到端加密 | ❌ | 当前消息明文存库，仅供 Demo |

---

## 3. 目录结构

```
lumi-chat/
├── start.bat                  # Windows 一键启动
├── start.sh                   # macOS/Linux 一键启动
├── web/
│   └── index.html             # 手机壳 Web 客户端（单文件，无构建）
├── server/
│   ├── server.js              # HTTP 路由 + 静态资源 + 启动入口
│   ├── src/
│   │   ├── db.js              # SQLite 建表、查询、种子数据
│   │   ├── auth.js            # 自研 HS256 JWT
│   │   └── wss.js             # 手写 RFC6455 WebSocket
│   └── data/                  # 运行时生成
│       ├── chat.db            # SQLite 数据库
│       ├── jwt.secret         # 签名密钥（自动生成）
│       └── uploads/           # 图片、视频文件
└── android/                   # Android Studio 工程（Kotlin + Compose）
    ├── app/src/main/java/com/lumi/chat/
    │   ├── MainActivity.kt
    │   ├── ChatViewModel.kt   # 全局状态 + 业务编排
    │   ├── data/              # Retrofit 接口、模型、ApiClient
    │   ├── ws/ChatSocket.kt   # OkHttp WebSocket + 重连
    │   ├── ui/                # 7 个 Compose 页面
    │   └── util/              # 图片压缩、时间格式化
    └── app/build.gradle.kts
```

---

## 4. 构建 Android App

### 环境

- Android Studio Hedgehog (2023.1.1) 或更高
- JDK 17（Android Studio 自带 JBR 即可）
- Android SDK 34

### 步骤

1. Android Studio → **Open** → 选择 `lumi-chat/android` 目录
2. 等待 Gradle Sync 完成（首次会下载依赖，约 3～8 分钟）
3. 修改 `app/build.gradle.kts` 里的服务端地址：

```kotlin
// 模拟器（Android Studio 自带 AVD）保持默认即可
buildConfigField("String", "API_BASE", "\"http://10.0.2.2:3000/\"")

// 真机：换成电脑的局域网 IP，注意结尾要有斜杠
// buildConfigField("String", "API_BASE", "\"http://192.168.1.8:3000/\"")
```

4. 手机与电脑连**同一个 WiFi**，先运行 `start.bat` 启动服务
5. 点击 Run ▶ 安装到手机

### 真机连不上服务端？

按顺序排查：

1. 电脑上 `ipconfig`（Windows）或 `ifconfig`（macOS）查到局域网 IP，把它填进 `API_BASE`
2. 手机浏览器访问 `http://电脑IP:3000`，能打开页面说明网络通
3. 打不开 → Windows 防火墙拦了 3000 端口，在「高级安全 Windows Defender 防火墙 → 入站规则」放行 3000
4. 手机和电脑不在同一网段（例如电脑连网线、手机连 WiFi）也会失败

> 如果只想先看界面，可以不改任何配置，用模拟器运行，`10.0.2.2` 就是宿主机。

---

## 5. 接口一览

所有接口以 `/api` 开头，除注册登录外都需要 `Authorization: Bearer <token>`。

| 方法 | 路径 | 作用 |
| --- | --- | --- |
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 登录 |
| GET | `/api/me` | 当前用户 |
| PATCH | `/api/me` | 修改昵称、签名 |
| GET | `/api/users/search?q=` | 搜索用户 |
| GET | `/api/users/suggest` | 推荐非好友用户 |
| GET | `/api/friends` | 好友列表 |
| POST | `/api/friends` | 添加好友（双向） |
| DELETE | `/api/friends/{id}` | 删除好友 |
| GET | `/api/chats` | 会话列表（含未读、最后一条消息） |
| POST | `/api/chats/direct` | 获取或创建单聊 |
| POST | `/api/chats/group` | 创建群聊 |
| GET | `/api/chats/{id}` | 会话详情与成员 |
| GET | `/api/chats/{id}/messages?beforeId=&limit=` | 历史消息（倒序游标） |
| POST | `/api/chats/{id}/messages` | 发送消息 |
| POST | `/api/chats/{id}/read` | 标记已读 |
| POST | `/api/chats/{id}/members` | 拉人进群 |
| POST | `/api/upload` | 上传图片/视频（base64） |

### WebSocket

连接：`ws://host:3000/ws?token=<token>`

客户端 → 服务端：

```json
{ "type": "message", "chatId": 1, "msgType": "text", "content": "你好" }
{ "type": "typing",  "chatId": 1 }
{ "type": "read",    "chatId": 1 }
{ "type": "ping" }
```

服务端 → 客户端：

```json
{ "type": "ready",    "user": {}, "chats": [] }
{ "type": "message",  "message": {} }
{ "type": "sent",     "message": {} }
{ "type": "typing",   "chatId": 1, "userId": 2, "nickname": "陈屿" }
{ "type": "presence", "userId": 2, "online": true }
{ "type": "read",     "chatId": 1, "userId": 2, "lastId": 128 }
```

---

## 6. 数据存储

- 数据库：`server/data/chat.db`（SQLite，WAL 模式）
- 媒体文件：`server/data/uploads/`，通过 `/uploads/<文件名>` 访问
- 会话表用 `direct_key`（两个用户 ID 排序拼接）唯一约束，保证单聊不重复
- 未读数不存字段，由 `messages` 与 `chat_members.last_read_at` 实时计算，避免计数漂移

**重置所有数据**：停止服务，删除 `server/data/` 目录，重新启动会重新写入种子数据。

---

## 7. 上线前必须补的

这是可运行的 Demo，不是一个可以直接上架的产品。真要做成 App，按优先级补：

**P0 · 安全**
- 全站 HTTPS / WSS（现在服务端是明文 HTTP）
- 消息内容加密存储，或做端到端加密
- 登录限流、验证码、异地登录检测
- 上传文件类型与大小双重校验（现在只校验 base64 头）

**P0 · 合规**
- 用户协议、隐私政策
- 实名认证（国内社交产品强制）
- 内容审核：文本敏感词 + 图片鉴黄，接入第三方审核 API
- 举报、拉黑、一键删除账号
- App 备案、软著、应用商店资质

**P1 · 基础设施**
- SQLite → PostgreSQL / MySQL，加连接池
- 媒体文件 → 对象存储（OSS/COS/S3）+ CDN
- 单机 WebSocket → Redis Pub/Sub 多实例广播
- 消息可靠投递：离线消息表 + 客户端 ACK + 消息 ID 去重
- 厂商推送（小米/华为/OPPO/vivo/APNs）

**P2 · 产品**
- 朋友圈/动态、语音消息、视频通话
- 消息撤回、引用、@ 提醒
- 群公告、群管理、禁言
- 推荐算法（现在只是随机）

---

## 8. 已知限制

- Android 端未包含单元测试，也未在真机跑过全流程（工程结构、依赖版本、API 调用已对齐服务端）
- Web 端发送视频走 base64，超过 12MB 会被拒绝；生产环境应改用分片上传
- 消息列表只做了向下分页接口，客户端暂未实现「上滑加载更多」
- 同一账号多端登录时，未读数在各端独立计算

---

技术栈：Kotlin 1.9.24 · Jetpack Compose (BOM 2024.06) · Retrofit 2.11 · OkHttp 4.12 · Coil 2.6 · Node.js 22 · node:sqlite · 原生 WebSocket
