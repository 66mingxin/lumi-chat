'use strict';
/**
 * 数据层：node:sqlite（Node 22 内置，零依赖）
 */
const { DatabaseSync } = require('node:sqlite');
const path = require('node:path');
const fs = require('node:fs');
const crypto = require('node:crypto');

const DATA_DIR = process.env.DATA_DIR || path.join(__dirname, '..', 'data');
const UPLOAD_DIR = path.join(DATA_DIR, 'uploads');
fs.mkdirSync(UPLOAD_DIR, { recursive: true });

const db = new DatabaseSync(path.join(DATA_DIR, 'chat.db'));
db.exec('PRAGMA journal_mode = WAL;');
db.exec('PRAGMA foreign_keys = ON;');

db.exec(`
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  phone         TEXT UNIQUE NOT NULL,
  password_hash TEXT NOT NULL,
  nickname      TEXT NOT NULL,
  avatar        TEXT,
  bio           TEXT DEFAULT '',
  gender        INTEGER DEFAULT 0,
  last_seen     INTEGER DEFAULT 0,
  created_at    INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS friends (
  user_id    INTEGER NOT NULL,
  friend_id  INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  PRIMARY KEY (user_id, friend_id)
);

CREATE TABLE IF NOT EXISTS chats (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  type       TEXT NOT NULL CHECK (type IN ('direct','group')),
  name       TEXT,
  avatar     TEXT,
  owner_id   INTEGER,
  direct_key TEXT UNIQUE,
  created_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS chat_members (
  chat_id      INTEGER NOT NULL,
  user_id      INTEGER NOT NULL,
  joined_at    INTEGER NOT NULL,
  last_read_at INTEGER DEFAULT 0,
  muted        INTEGER DEFAULT 0,
  PRIMARY KEY (chat_id, user_id)
);

CREATE TABLE IF NOT EXISTS messages (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  chat_id    INTEGER NOT NULL,
  sender_id  INTEGER NOT NULL,
  type       TEXT NOT NULL DEFAULT 'text',
  content    TEXT,
  media_url  TEXT,
  width      INTEGER,
  height     INTEGER,
  duration   INTEGER,
  created_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_msg_chat ON messages(chat_id, id);
`);

/* ---------------- 工具 ---------------- */
const now = () => Date.now();

function hashPassword(pwd) {
  const salt = crypto.randomBytes(16).toString('hex');
  const hash = crypto.scryptSync(pwd, salt, 32).toString('hex');
  return `${salt}:${hash}`;
}

function verifyPassword(pwd, stored) {
  const [salt, hash] = String(stored).split(':');
  if (!salt || !hash) return false;
  const test = crypto.scryptSync(pwd, salt, 32).toString('hex');
  const a = Buffer.from(hash, 'hex');
  const b = Buffer.from(test, 'hex');
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

function publicUser(u) {
  if (!u) return null;
  return {
    id: u.id,
    phone: u.phone,
    nickname: u.nickname,
    avatar: u.avatar || null,
    bio: u.bio || '',
    gender: u.gender || 0,
    online: !!u.online,
    lastSeen: u.last_seen || 0,
  };
}

/* ---------------- 用户 ---------------- */
const userQ = {
  byPhone: db.prepare('SELECT * FROM users WHERE phone = ?'),
  byId: db.prepare('SELECT * FROM users WHERE id = ?'),
  insert: db.prepare(
    'INSERT INTO users (phone, password_hash, nickname, avatar, bio, gender, created_at) VALUES (?,?,?,?,?,?,?)'
  ),
  updateProfile: db.prepare('UPDATE users SET nickname = ?, bio = ?, avatar = ? WHERE id = ?'),
  touch: db.prepare('UPDATE users SET last_seen = ? WHERE id = ?'),
  search: db.prepare(
    "SELECT * FROM users WHERE nickname LIKE ? OR phone LIKE ? ORDER BY id LIMIT 20"
  ),
};

function createUser({ phone, password, nickname, avatar = null, bio = '', gender = 0 }) {
  const info = userQ.insert.run(
    phone,
    hashPassword(password),
    nickname,
    avatar,
    bio,
    gender,
    now()
  );
  return userQ.byId.get(Number(info.lastInsertRowid));
}

/* ---------------- 好友 ---------------- */
const friendQ = {
  add: db.prepare('INSERT OR IGNORE INTO friends (user_id, friend_id, created_at) VALUES (?,?,?)'),
  remove: db.prepare('DELETE FROM friends WHERE user_id = ? AND friend_id = ?'),
  list: db.prepare(
    `SELECT u.* FROM friends f JOIN users u ON u.id = f.friend_id
     WHERE f.user_id = ? ORDER BY u.nickname COLLATE NOCASE`
  ),
  exists: db.prepare('SELECT 1 AS ok FROM friends WHERE user_id = ? AND friend_id = ?'),
};

function addFriendBoth(a, b) {
  if (a === b) return;
  friendQ.add.run(a, b, now());
  friendQ.add.run(b, a, now());
}

/* ---------------- 会话 ---------------- */
const chatQ = {
  byId: db.prepare('SELECT * FROM chats WHERE id = ?'),
  byDirectKey: db.prepare('SELECT * FROM chats WHERE direct_key = ?'),
  insertDirect: db.prepare(
    "INSERT INTO chats (type, owner_id, direct_key, created_at) VALUES ('direct', ?, ?, ?)"
  ),
  insertGroup: db.prepare(
    "INSERT INTO chats (type, name, avatar, owner_id, created_at) VALUES ('group', ?, ?, ?, ?)"
  ),
  addMember: db.prepare(
    'INSERT OR IGNORE INTO chat_members (chat_id, user_id, joined_at, last_read_at) VALUES (?,?,?,0)'
  ),
  members: db.prepare(
    `SELECT u.*, m.last_read_at, m.joined_at FROM chat_members m
     JOIN users u ON u.id = m.user_id WHERE m.chat_id = ? ORDER BY m.joined_at`
  ),
  memberIds: db.prepare('SELECT user_id FROM chat_members WHERE chat_id = ?'),
  isMember: db.prepare('SELECT 1 AS ok FROM chat_members WHERE chat_id = ? AND user_id = ?'),
  myChats: db.prepare(
    `SELECT c.*, m.last_read_at FROM chat_members m JOIN chats c ON c.id = m.chat_id
     WHERE m.user_id = ?`
  ),
  setRead: db.prepare('UPDATE chat_members SET last_read_at = ? WHERE chat_id = ? AND user_id = ?'),
  updateGroup: db.prepare('UPDATE chats SET name = ? WHERE id = ?'),
};

function getOrCreateDirect(a, b) {
  const key = a < b ? `${a}_${b}` : `${b}_${a}`;
  const found = chatQ.byDirectKey.get(key);
  if (found) return found;
  const info = chatQ.insertDirect.run(a, key, now());
  const id = Number(info.lastInsertRowid);
  chatQ.addMember.run(id, a, now());
  chatQ.addMember.run(id, b, now());
  return chatQ.byId.get(id);
}

/* ---------------- 消息 ---------------- */
const msgQ = {
  insert: db.prepare(
    `INSERT INTO messages (chat_id, sender_id, type, content, media_url, width, height, duration, created_at)
     VALUES (?,?,?,?,?,?,?,?,?)`
  ),
  byId: db.prepare(
    `SELECT m.*, u.nickname AS sender_nickname, u.avatar AS sender_avatar
     FROM messages m JOIN users u ON u.id = m.sender_id WHERE m.id = ?`
  ),
  page: db.prepare(
    `SELECT m.*, u.nickname AS sender_nickname, u.avatar AS sender_avatar
     FROM messages m JOIN users u ON u.id = m.sender_id
     WHERE m.chat_id = ? AND m.id < ? ORDER BY m.id DESC LIMIT ?`
  ),
  last: db.prepare(
    `SELECT m.*, u.nickname AS sender_nickname FROM messages m
     JOIN users u ON u.id = m.sender_id WHERE m.chat_id = ? ORDER BY m.id DESC LIMIT 1`
  ),
  unread: db.prepare(
    'SELECT COUNT(*) AS n FROM messages WHERE chat_id = ? AND sender_id != ? AND id > ?'
  ),
};

function insertMessage(chatId, senderId, msg) {
  const info = msgQ.insert.run(
    chatId,
    senderId,
    msg.type || 'text',
    msg.content || null,
    msg.mediaUrl || null,
    msg.width || null,
    msg.height || null,
    msg.duration || null,
    now()
  );
  return msgQ.byId.get(Number(info.lastInsertRowid));
}

function messageDto(m) {
  return {
    id: m.id,
    chatId: m.chat_id,
    senderId: m.sender_id,
    senderName: m.sender_nickname,
    senderAvatar: m.sender_avatar || null,
    type: m.type,
    content: m.content,
    mediaUrl: m.media_url,
    width: m.width,
    height: m.height,
    duration: m.duration,
    createdAt: m.created_at,
  };
}

/* ---------------- 会话聚合 ---------------- */
function chatSummary(chat, userId) {
  const members = chatQ.members.all(chat.id);
  const last = msgQ.last.get(chat.id);
  const unread = msgQ.unread.get(chat.id, userId, chat.last_read_at || 0).n;

  let name = chat.name;
  let avatar = chat.avatar;
  if (chat.type === 'direct') {
    const other = members.find((m) => m.id !== userId);
    name = other ? other.nickname : '未知用户';
    avatar = other ? other.avatar : null;
  }
  return {
    id: chat.id,
    type: chat.type,
    name,
    avatar,
    ownerId: chat.owner_id,
    memberCount: members.length,
    unread,
    lastMessage: last ? messageDto(last) : null,
    updatedAt: last ? last.created_at : chat.created_at,
    members: members.map((m) => publicUser(m)),
  };
}

/* ---------------- 种子数据 ---------------- */
function seed() {
  const count = db.prepare('SELECT COUNT(*) AS n FROM users').get().n;
  if (count > 0) return;

  const people = [
    { phone: '13800000001', nickname: '林小满', gender: 2, bio: '周末爬山，工作日发呆' },
    { phone: '13800000002', nickname: '陈屿', gender: 1, bio: '摄影 / 咖啡 / 骑行' },
    { phone: '13800000003', nickname: 'Aki', gender: 2, bio: '一起去看海吧' },
    { phone: '13800000004', nickname: '老周', gender: 1, bio: '话不多，但靠谱' },
    { phone: '13800000005', nickname: '苏喂喂', gender: 2, bio: '每天都要开心一点' },
    { phone: '13800000006', nickname: '沈知意', gender: 2, bio: '读书、写字、养猫' },
    { phone: '13800000007', nickname: 'Kaito', gender: 1, bio: '滑板与黑胶唱片' },
    { phone: '13800000008', nickname: '小鹿', gender: 2, bio: '想去看一次极光' },
    { phone: '13800000009', nickname: '阿哲', gender: 1, bio: '健身第三年，仍在坚持' },
    { phone: '13800000010', nickname: 'Momo', gender: 2, bio: '甜品店打工中' },
  ];
  const users = people.map((p) =>
    createUser({ ...p, password: '123456' })
  );

  const [me, chen, aki, zhou, su, shen, kaito, lu, zhe, momo] = users;
  [chen, aki, zhou].forEach((u) => addFriendBoth(me.id, u.id));
  addFriendBoth(chen.id, aki.id);
  addFriendBoth(aki.id, su.id);

  // 单聊历史
  const c1 = getOrCreateDirect(me.id, chen.id);
  [
    { s: chen.id, t: 'text', c: '周六去香山吗？听说叶子红了', off: -7200e3 },
    { s: me.id, t: 'text', c: '可以啊，几点集合', off: -7000e3 },
    { s: chen.id, t: 'text', c: '八点地铁口，我带相机', off: -6900e3 },
  ].forEach((m) => {
    const info = msgQ.insert.run(c1.id, m.s, m.t, m.c, null, null, null, null, now() + m.off);
  });

  const c2 = getOrCreateDirect(me.id, aki.id);
  [
    { s: aki.id, t: 'text', c: '你上次发的那家咖啡店叫什么来着', off: -3600e3 * 5 },
    { s: me.id, t: 'text', c: '拾光，在安定门那边', off: -3600e3 * 4.9 },
    { s: aki.id, t: 'text', c: '收到，周末去打卡 ☕️', off: -3600e3 * 4.8 },
  ].forEach((m) => {
    msgQ.insert.run(c2.id, m.s, m.t, m.c, null, null, null, null, now() + m.off);
  });

  const c3 = getOrCreateDirect(me.id, zhou.id);
  [{ s: zhou.id, t: 'text', c: '文件发你了，看下有没有问题', off: -86400e3 }].forEach((m) => {
    msgQ.insert.run(c3.id, m.s, m.t, m.c, null, null, null, null, now() + m.off);
  });

  // 群聊
  const info = chatQ.insertGroup.run('周末爬山搭子', null, me.id, now() - 86400e3 * 3);
  const gid = Number(info.lastInsertRowid);
  [me, chen, aki, zhou].forEach((u) => chatQ.addMember.run(gid, u.id, now()));
  [
    { s: chen.id, c: '这周六香山，报名接龙', off: -86400e3 * 2 },
    { s: aki.id, c: '1', off: -86400e3 * 2 + 60e3 },
    { s: zhou.id, c: '2', off: -86400e3 * 2 + 120e3 },
    { s: me.id, c: '3，我带点橘子', off: -86400e3 * 2 + 180e3 },
  ].forEach((m) => msgQ.insert.run(gid, m.s, 'text', m.c, null, null, null, null, now() + m.off));

  // 让"我"的会话有未读
  chatQ.setRead.run(now() - 3600e3 * 6, c2.id, me.id);
  console.log('[db] 种子数据已写入，演示账号 13800000001 / 123456');
}

seed();

module.exports = {
  db,
  now,
  UPLOAD_DIR,
  DATA_DIR,
  hashPassword,
  verifyPassword,
  publicUser,
  userQ,
  createUser,
  friendQ,
  addFriendBoth,
  chatQ,
  getOrCreateDirect,
  msgQ,
  insertMessage,
  messageDto,
  chatSummary,
};
