'use strict';
/**
 * 聊天服务端（零依赖）
 *   node --no-warnings server.js
 */
const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');

const [nodeMajor, nodeMinor] = process.versions.node.split('.').map(Number);
if (nodeMajor < 22 || (nodeMajor === 22 && nodeMinor < 5)) {
  console.error(`\n  需要 Node.js 22.5 或更高版本（当前 ${process.versions.node}）`);
  console.error('  下载地址：https://nodejs.org/zh-cn\n');
  process.exit(1);
}

const DB = require('./src/db');
const { sign, verify } = require('./src/auth');
const { WsServer } = require('./src/wss');

const PORT = Number(process.env.PORT || 3000);
const WEB_DIR = path.join(__dirname, '..', 'web');
const MAX_BODY = 25 * 1024 * 1024;

/* ------------------------------ 基础工具 ------------------------------ */
class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function json(res, status, data) {
  const body = JSON.stringify(data);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
    'Cache-Control': 'no-store',
  });
  res.end(body);
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let size = 0;
    const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > MAX_BODY) {
        reject(new HttpError(413, '内容过大，单次请求请小于 25MB'));
        req.destroy();
        return;
      }
      chunks.push(c);
    });
    req.on('end', () => {
      const raw = Buffer.concat(chunks).toString('utf8');
      if (!raw) return resolve({});
      try {
        resolve(JSON.parse(raw));
      } catch {
        reject(new HttpError(400, '请求体不是合法 JSON'));
      }
    });
    req.on('error', reject);
  });
}

function authUser(req, url) {
  const header = req.headers.authorization || '';
  const token = header.startsWith('Bearer ') ? header.slice(7) : url.searchParams.get('token');
  const payload = verify(token);
  if (!payload) throw new HttpError(401, '登录已失效，请重新登录');
  const user = DB.userQ.byId.get(payload.uid);
  if (!user) throw new HttpError(401, '用户不存在');
  return user;
}

function present(u) {
  const p = DB.publicUser(u);
  if (!p) return null;
  p.online = wss.isOnline(p.id);
  p.isFriend = false;
  return p;
}

const now = DB.now;

/* ------------------------------ 业务逻辑 ------------------------------ */
function ensureMember(chatId, userId) {
  const chat = DB.chatQ.byId.get(chatId);
  if (!chat) throw new HttpError(404, '会话不存在');
  if (!DB.chatQ.isMember.get(chatId, userId)) throw new HttpError(403, '你不在这个会话里');
  return chat;
}

function sendMessage(userId, chatId, body) {
  ensureMember(chatId, userId);
  const type = ['text', 'image', 'video', 'system'].includes(body.type) ? body.type : 'text';
  const content = (body.content || '').toString().slice(0, 4000);
  if (type === 'text' && !content.trim()) throw new HttpError(400, '消息不能为空');
  if ((type === 'image' || type === 'video') && !body.mediaUrl) throw new HttpError(400, '缺少媒体地址');

  const msg = DB.insertMessage(chatId, userId, {
    type,
    content,
    mediaUrl: body.mediaUrl,
    width: Number(body.width) || null,
    height: Number(body.height) || null,
    duration: Number(body.duration) || null,
  });

  DB.chatQ.setRead.run(msg.id, chatId, userId);

  const dto = DB.messageDto(msg);
  const memberIds = DB.chatQ.memberIds.all(chatId).map((r) => r.user_id);
  wss.toChat(memberIds, { type: 'message', message: dto });

  return dto;
}

/* ------------------------------ 路由 ------------------------------ */
const routes = [];
const route = (method, pattern, handler) => routes.push({ method, pattern, handler });

route('POST', /^\/api\/auth\/register$/, async (req, res, ctx) => {
  const { phone, password, nickname } = await readBody(req);
  if (!/^1\d{10}$/.test(String(phone || ''))) throw new HttpError(400, '请输入 11 位手机号');
  if (String(password || '').length < 6) throw new HttpError(400, '密码至少 6 位');
  const name = String(nickname || '').trim();
  if (name.length < 1 || name.length > 20) throw new HttpError(400, '昵称长度 1-20 个字符');
  if (DB.userQ.byPhone.get(phone)) throw new HttpError(409, '这个手机号已经注册过了');

  const user = DB.createUser({ phone, password, nickname: name });
  const token = sign({ uid: user.id });
  return json(res, 200, { token, user: present(user) });
});

route('POST', /^\/api\/auth\/login$/, async (req, res) => {
  const { phone, password } = await readBody(req);
  const user = DB.userQ.byPhone.get(String(phone || ''));
  if (!user || !DB.verifyPassword(String(password || ''), user.password_hash)) {
    throw new HttpError(401, '手机号或密码不对');
  }
  DB.userQ.touch.run(now(), user.id);
  return json(res, 200, { token: sign({ uid: user.id }), user: present(user) });
});

route('GET', /^\/api\/me$/, async (req, res, ctx) => {
  const p = present(ctx.user);
  p.friendCount = DB.friendQ.list.all(ctx.user.id).length;
  return json(res, 200, { user: p });
});

route('PATCH', /^\/api\/me$/, async (req, res, ctx) => {
  const body = await readBody(req);
  const nickname = String(body.nickname || ctx.user.nickname).trim().slice(0, 20);
  const bio = String(body.bio ?? ctx.user.bio ?? '').slice(0, 100);
  const avatar = body.avatar ?? ctx.user.avatar;
  DB.userQ.updateProfile.run(nickname, bio, avatar, ctx.user.id);
  return json(res, 200, { user: present(DB.userQ.byId.get(ctx.user.id)) });
});

route('GET', /^\/api\/users\/search$/, async (req, res, ctx) => {
  const q = (ctx.url.searchParams.get('q') || '').trim();
  if (!q) return json(res, 200, { users: [] });
  const like = `%${q}%`;
  const users = DB.userQ.search
    .all(like, like)
    .filter((u) => u.id !== ctx.user.id)
    .map((u) => {
      const p = present(u);
      p.isFriend = !!DB.friendQ.exists.get(ctx.user.id, u.id);
      return p;
    });
  return json(res, 200, { users });
});

route('GET', /^\/api\/users\/suggest$/, async (req, res, ctx) => {
  const friendIds = new Set(DB.friendQ.list.all(ctx.user.id).map((u) => u.id));
  const rows = DB.db
    .prepare('SELECT * FROM users WHERE id != ? ORDER BY RANDOM() LIMIT 20')
    .all(ctx.user.id)
    .filter((u) => !friendIds.has(u.id))
    .slice(0, 8);
  return json(res, 200, { users: rows.map((u) => present(u)) });
});

route('GET', /^\/api\/friends$/, async (req, res, ctx) => {
  const list = DB.friendQ.list.all(ctx.user.id).map((u) => {
    const p = present(u);
    p.isFriend = true;
    return p;
  });
  return json(res, 200, { friends: list });
});

route('POST', /^\/api\/friends$/, async (req, res, ctx) => {
  const { userId } = await readBody(req);
  const target = DB.userQ.byId.get(Number(userId));
  if (!target) throw new HttpError(404, '用户不存在');
  if (target.id === ctx.user.id) throw new HttpError(400, '不能加自己');
  DB.addFriendBoth(ctx.user.id, target.id);
  wss.toUser(target.id, { type: 'friend', user: present(ctx.user) });
  return json(res, 200, { friend: present(target), chat: DB.chatSummary(
    DB.getOrCreateDirect(ctx.user.id, target.id), ctx.user.id) });
});

route('DELETE', /^\/api\/friends\/(\d+)$/, async (req, res, ctx, m) => {
  const fid = Number(m[1]);
  DB.friendQ.remove.run(ctx.user.id, fid);
  DB.friendQ.remove.run(fid, ctx.user.id);
  return json(res, 200, { ok: true });
});

route('GET', /^\/api\/chats$/, async (req, res, ctx) => {
  const rows = DB.chatQ.myChats.all(ctx.user.id);
  const chats = rows.map((c) => DB.chatSummary(c, ctx.user.id));
  chats.sort((a, b) => b.updatedAt - a.updatedAt);
  return json(res, 200, { chats });
});

route('POST', /^\/api\/chats\/direct$/, async (req, res, ctx) => {
  const { userId } = await readBody(req);
  const target = DB.userQ.byId.get(Number(userId));
  if (!target) throw new HttpError(404, '用户不存在');
  if (target.id === ctx.user.id) throw new HttpError(400, '不能和自己聊天');
  const chat = DB.getOrCreateDirect(ctx.user.id, target.id);
  return json(res, 200, { chat: DB.chatSummary(chat, ctx.user.id) });
});

route('POST', /^\/api\/chats\/group$/, async (req, res, ctx) => {
  const { name, memberIds = [] } = await readBody(req);
  const title = String(name || '').trim();
  if (!title) throw new HttpError(400, '群名称不能为空');
  const ids = [...new Set([ctx.user.id, ...memberIds.map(Number)])].filter((id) =>
    DB.userQ.byId.get(id)
  );
  if (ids.length < 2) throw new HttpError(400, '群聊至少需要 2 个人');
  const info = DB.chatQ.insertGroup.run(title.slice(0, 30), null, ctx.user.id, now());
  const chatId = Number(info.lastInsertRowid);
  ids.forEach((id) => DB.chatQ.addMember.run(chatId, id, now()));
  const chat = DB.chatQ.byId.get(chatId);
  const summary = DB.chatSummary(chat, ctx.user.id);
  wss.toChat(ids, { type: 'chat', chat: summary });
  return json(res, 200, { chat: summary });
});

route('GET', /^\/api\/chats\/(\d+)$/, async (req, res, ctx, m) => {
  const chatId = Number(m[1]);
  const chat = ensureMember(chatId, ctx.user.id);
  chat.last_read_at = DB.chatQ.isMember.get(chatId, ctx.user.id) ? 0 : 0;
  const summary = DB.chatSummary(chat, ctx.user.id);
  return json(res, 200, { chat: summary });
});

route('GET', /^\/api\/chats\/(\d+)\/messages$/, async (req, res, ctx, m) => {
  const chatId = Number(m[1]);
  ensureMember(chatId, ctx.user.id);
  const before = Number(ctx.url.searchParams.get('beforeId') || Number.MAX_SAFE_INTEGER);
  const limit = Math.min(Number(ctx.url.searchParams.get('limit') || 30), 100);
  const rows = DB.msgQ.page.all(chatId, before, limit);
  const messages = rows.reverse().map(DB.messageDto);
  return json(res, 200, { messages, hasMore: rows.length === limit });
});

route('POST', /^\/api\/chats\/(\d+)\/messages$/, async (req, res, ctx, m) => {
  const body = await readBody(req);
  const dto = sendMessage(ctx.user.id, Number(m[1]), body);
  return json(res, 200, { message: dto });
});

route('POST', /^\/api\/chats\/(\d+)\/read$/, async (req, res, ctx, m) => {
  const chatId = Number(m[1]);
  ensureMember(chatId, ctx.user.id);
  const last = DB.msgQ.last.get(chatId);
  DB.chatQ.setRead.run(last ? last.id : 0, chatId, ctx.user.id);
  const members = DB.chatQ.memberIds.all(chatId).map((r) => r.user_id);
  wss.toChat(members, { type: 'read', chatId, userId: ctx.user.id, lastId: last ? last.id : 0 });
  return json(res, 200, { ok: true });
});

route('POST', /^\/api\/chats\/(\d+)\/members$/, async (req, res, ctx, m) => {
  const chatId = Number(m[1]);
  ensureMember(chatId, ctx.user.id);
  const { memberIds = [] } = await readBody(req);
  const added = [];
  for (const raw of memberIds) {
    const id = Number(raw);
    if (!DB.userQ.byId.get(id)) continue;
    if (DB.chatQ.isMember.get(chatId, id)) continue;
    DB.chatQ.addMember.run(chatId, id, now());
    added.push(id);
  }
  if (added.length) {
    const members = DB.chatQ.memberIds.all(chatId).map((r) => r.user_id);
    wss.toChat(members, { type: 'chat', chat: DB.chatSummary(DB.chatQ.byId.get(chatId), ctx.user.id) });
  }
  return json(res, 200, { added });
});

route('POST', /^\/api\/upload$/, async (req, res, ctx) => {
  const { dataUrl, base64, mime, filename } = await readBody(req);
  let buf = null;
  let type = mime || '';

  const input = dataUrl || base64;
  if (!input) throw new HttpError(400, '缺少文件内容');

  const match = /^data:([\w/+.-]+);base64,(.*)$/s.exec(input);
  if (match) {
    type = match[1];
    buf = Buffer.from(match[2], 'base64');
  } else {
    buf = Buffer.from(input, 'base64');
  }
  if (!buf || !buf.length) throw new HttpError(400, '文件为空');

  const extMap = {
    'image/jpeg': 'jpg',
    'image/png': 'png',
    'image/gif': 'gif',
    'image/webp': 'webp',
    'video/mp4': 'mp4',
    'video/quicktime': 'mov',
    'video/webm': 'webm',
  };
  let ext = extMap[type];
  if (!ext && filename) ext = path.extname(filename).replace('.', '').toLowerCase();
  if (!ext) ext = type.startsWith('video/') ? 'mp4' : 'jpg';
  if (!/^[a-z0-9]{1,5}$/.test(ext)) ext = 'bin';

  const name = `${Date.now().toString(36)}_${crypto.randomBytes(6).toString('hex')}.${ext}`;
  fs.writeFileSync(path.join(DB.UPLOAD_DIR, name), buf);

  return json(res, 200, {
    url: `/uploads/${name}`,
    size: buf.length,
    mime: type,
    kind: type.startsWith('video/') ? 'video' : 'image',
  });
});

/* ------------------------------ 静态资源 ------------------------------ */
const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.gif': 'image/gif',
  '.webp': 'image/webp',
  '.svg': 'image/svg+xml',
  '.mp4': 'video/mp4',
  '.mov': 'video/quicktime',
  '.webm': 'video/webm',
  '.ico': 'image/x-icon',
};

function serveFile(res, filePath, { range } = {}) {
  let stat;
  try {
    stat = fs.statSync(filePath);
    if (!stat.isFile()) throw new Error('not file');
  } catch {
    return json(res, 404, { error: '文件不存在' });
  }
  const ext = path.extname(filePath).toLowerCase();
  const headers = {
    'Content-Type': MIME[ext] || 'application/octet-stream',
    'Accept-Ranges': 'bytes',
    'Cache-Control': ext.match(/\.(png|jpg|jpeg|gif|webp|mp4|webm|mov)$/) ? 'public, max-age=86400' : 'no-cache',
  };

  if (range) {
    const m = /bytes=(\d*)-(\d*)/.exec(range);
    if (m) {
      let start = m[1] ? Number(m[1]) : 0;
      let end = m[2] ? Number(m[2]) : stat.size - 1;
      if (start >= stat.size) {
        res.writeHead(416, { 'Content-Range': `bytes */${stat.size}` });
        return res.end();
      }
      end = Math.min(end, stat.size - 1);
      headers['Content-Range'] = `bytes ${start}-${end}/${stat.size}`;
      headers['Content-Length'] = end - start + 1;
      res.writeHead(206, headers);
      return fs.createReadStream(filePath, { start, end }).pipe(res);
    }
  }
  headers['Content-Length'] = stat.size;
  res.writeHead(200, headers);
  fs.createReadStream(filePath).pipe(res);
}

function serveStatic(req, res, url) {
  if (url.pathname.startsWith('/uploads/')) {
    const name = path.basename(url.pathname);
    return serveFile(res, path.join(DB.UPLOAD_DIR, name), { range: req.headers.range });
  }
  let rel = decodeURIComponent(url.pathname);
  if (rel === '/' || rel === '') rel = '/index.html';
  const filePath = path.join(WEB_DIR, path.normalize(rel));
  if (!filePath.startsWith(WEB_DIR)) return json(res, 403, { error: '禁止访问' });
  return serveFile(res, filePath);
}

/* ------------------------------ 启动 ------------------------------ */
const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host || 'localhost'}`);
  const { pathname } = url;

  res.setHeader('Access-Control-Allow-Origin', req.headers.origin || '*');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization');
  res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PATCH, DELETE, OPTIONS');
  if (req.method === 'OPTIONS') {
    res.writeHead(204);
    return res.end();
  }

  if (!pathname.startsWith('/api/')) return serveStatic(req, res, url);

  try {
    for (const r of routes) {
      if (r.method !== req.method) continue;
      const m = r.pattern.exec(pathname);
      if (!m) continue;
      const ctx = { url, user: null };
      if (!/^\/api\/auth\//.test(pathname)) ctx.user = authUser(req, url);
      await r.handler(req, res, ctx, m);
      return;
    }
    json(res, 404, { error: '接口不存在' });
  } catch (err) {
    const status = err.status || 500;
    if (status === 500) console.error('[api]', pathname, err);
    json(res, status, { error: err.message || '服务器开小差了' });
  }
});

const wss = new WsServer(server, { pathname: '/ws' });

wss.on('connection', (conn) => {
  const payload = verify(conn.meta.token);
  if (!payload) {
    conn.send({ type: 'error', message: '鉴权失败' });
    return conn.close(4001, 'auth');
  }

  const user = DB.userQ.byId.get(payload.uid);
  if (!user) return conn.close(4001, 'auth');

  wss.bind(conn, user.id);
  DB.userQ.touch.run(now(), user.id);

  const chats = DB.chatQ.myChats
    .all(user.id)
    .map((c) => DB.chatSummary(c, user.id))
    .sort((a, b) => b.updatedAt - a.updatedAt);

  conn.send({ type: 'ready', user: present(user), chats });

  // 通知在线
  const friendIds = DB.friendQ.list.all(user.id).map((u) => u.id);
  friendIds.forEach((fid) => wss.toUser(fid, { type: 'presence', userId: user.id, online: true }));
});

wss.on('message', (conn, msg) => {
  if (!conn.userId) return;
  try {
    switch (msg.type) {
      case 'message': {
        const dto = sendMessage(conn.userId, Number(msg.chatId), {
          type: msg.msgType,
          content: msg.content,
          mediaUrl: msg.mediaUrl,
          width: msg.width,
          height: msg.height,
          duration: msg.duration,
        });
        conn.send({ type: 'sent', message: dto });
        break;
      }
      case 'typing': {
        const chatId = Number(msg.chatId);
        if (!DB.chatQ.isMember.get(chatId, conn.userId)) return;
        const u = DB.userQ.byId.get(conn.userId);
        const ids = DB.chatQ.memberIds.all(chatId).map((r) => r.user_id);
        wss.toChat(
          ids,
          { type: 'typing', chatId, userId: conn.userId, nickname: u.nickname },
          conn.userId
        );
        break;
      }
      case 'read': {
        const chatId = Number(msg.chatId);
        if (!DB.chatQ.isMember.get(chatId, conn.userId)) return;
        const last = DB.msgQ.last.get(chatId);
        DB.chatQ.setRead.run(last ? last.id : 0, chatId, conn.userId);
        const ids = DB.chatQ.memberIds.all(chatId).map((r) => r.user_id);
        wss.toChat(ids, {
          type: 'read',
          chatId,
          userId: conn.userId,
          lastId: last ? last.id : 0,
        });
        break;
      }
      case 'ping':
        conn.lastPong = Date.now();
        conn.send({ type: 'pong', t: Date.now() });
        break;
      default:
        break;
    }
  } catch (err) {
    conn.send({ type: 'error', message: err.message || '发送失败' });
  }
});

wss.on('offline', (userId) => {
  DB.userQ.touch.run(now(), userId);
  const friendIds = DB.friendQ.list.all(userId).map((u) => u.id);
  friendIds.forEach((fid) => wss.toUser(fid, { type: 'presence', userId, online: false, lastSeen: now() }));
});

wss.on('connectionClosed', (conn) => {
  if (conn.userId) DB.userQ.touch.run(now(), conn.userId);
});

server.listen(PORT, () => {
  console.log(`\n  聊天服务已启动  http://localhost:${PORT}`);
  console.log(`  Web 预览客户端   http://localhost:${PORT}/`);
  console.log(`  演示账号        13800000001 / 123456（另有 13800000002~05）`);
  console.log(`  媒体文件目录    ${DB.UPLOAD_DIR}\n`);
});

process.on('SIGINT', () => {
  console.log('\n再见');
  process.exit(0);
});
