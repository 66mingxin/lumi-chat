'use strict';
/**
 * 手写 WebSocket 服务端（RFC 6455 子集：text / ping / pong / close）
 * 只依赖 node 内置模块，避免引入 ws 包。
 */
const crypto = require('node:crypto');
const { EventEmitter } = require('node:events');

const GUID = '258EAFA5-E914-47DA-95CA-C5AB0DC85B11';

function frame(opcode, payload) {
  const data = Buffer.isBuffer(payload) ? payload : Buffer.from(String(payload), 'utf8');
  const len = data.length;
  let head;
  if (len < 126) {
    head = Buffer.alloc(2);
    head[1] = len;
  } else if (len < 65536) {
    head = Buffer.alloc(4);
    head[1] = 126;
    head.writeUInt16BE(len, 2);
  } else {
    head = Buffer.alloc(10);
    head[1] = 127;
    head.writeBigUInt64BE(BigInt(len), 2);
  }
  head[0] = 0x80 | opcode;
  return Buffer.concat([head, data]);
}

class Conn extends EventEmitter {
  constructor(socket, req) {
    super();
    this.socket = socket;
    this.req = req;
    this.buf = Buffer.alloc(0);
    this.alive = true;
    this.userId = null;
    this.meta = {};

    socket.on('data', (chunk) => this._onData(chunk));
    socket.on('close', () => this._closed());
    socket.on('error', () => this._closed());
    socket.on('end', () => this._closed());
  }

  _closed() {
    if (!this.alive) return;
    this.alive = false;
    this.emit('close');
  }

  _onData(chunk) {
    this.buf = Buffer.concat([this.buf, chunk]);
    // 防御：单条帧最大 2MB
    if (this.buf.length > 4 * 1024 * 1024) return this.close(1009, 'too large');

    while (this.buf.length >= 2) {
      const b0 = this.buf[0];
      const b1 = this.buf[1];
      const fin = (b0 & 0x80) !== 0;
      const opcode = b0 & 0x0f;
      const masked = (b1 & 0x80) !== 0;
      let len = b1 & 0x7f;
      let off = 2;

      if (len === 126) {
        if (this.buf.length < 4) return;
        len = this.buf.readUInt16BE(2);
        off = 4;
      } else if (len === 127) {
        if (this.buf.length < 10) return;
        const big = this.buf.readBigUInt64BE(2);
        if (big > 4194304n) return this.close(1009, 'too large');
        len = Number(big);
        off = 10;
      }

      let mask = null;
      if (masked) {
        if (this.buf.length < off + 4) return;
        mask = this.buf.subarray(off, off + 4);
        off += 4;
      }
      if (this.buf.length < off + len) return;

      const payload = Buffer.from(this.buf.subarray(off, off + len));
      if (mask) for (let i = 0; i < payload.length; i++) payload[i] ^= mask[i & 3];
      this.buf = this.buf.subarray(off + len);

      if (!fin && opcode !== 0) continue; // 简化：忽略分片

      switch (opcode) {
        case 0x1:
          try {
            this.emit('message', JSON.parse(payload.toString('utf8')));
          } catch {
            this.emit('message', { raw: payload.toString('utf8') });
          }
          break;
        case 0x8:
          this.close(1000, 'bye');
          break;
        case 0x9:
          this._write(frame(0xa, payload));
          break;
        case 0xa:
        default:
          break;
      }
    }
  }

  _write(buf) {
    if (!this.alive || this.socket.destroyed) return false;
    try {
      this.socket.write(buf);
      return true;
    } catch {
      return false;
    }
  }

  send(obj) {
    return this._write(frame(0x1, JSON.stringify(obj)));
  }

  ping() {
    return this._write(frame(0x9, Buffer.alloc(0)));
  }

  close(code = 1000, reason = '') {
    if (!this.alive) return;
    const body = Buffer.alloc(2 + Buffer.byteLength(reason));
    body.writeUInt16BE(code, 0);
    body.write(reason, 2);
    this._write(frame(0x8, body));
    this.alive = false;
    setTimeout(() => {
      try {
        this.socket.end();
      } catch {}
    }, 30);
    this.emit('close');
  }
}

class WsServer extends EventEmitter {
  constructor(httpServer, { pathname = '/ws', onUpgrade } = {}) {
    super();
    this.pathname = pathname;
    this.conns = new Set();
    this.byUser = new Map(); // userId -> Set<Conn>
    this.onUpgrade = onUpgrade;

    httpServer.on('upgrade', (req, socket, head) => {
      const url = new URL(req.url, 'http://localhost');
      if (url.pathname !== this.pathname) return socket.destroy();
      this._handshake(req, socket, url);
    });

    // 心跳
    this.timer = setInterval(() => {
      for (const c of this.conns) {
        if (!c.alive) continue;
        if (c.lastPong && Date.now() - c.lastPong > 90000) c.close(1001, 'timeout');
        else c.ping();
      }
    }, 30000);
    this.timer.unref?.();
  }

  _handshake(req, socket, url) {
    const key = req.headers['sec-websocket-key'];
    if (!key) return socket.destroy();

    const accept = crypto
      .createHash('sha1')
      .update(key + GUID)
      .digest('base64');

    socket.write(
      'HTTP/1.1 101 Switching Protocols\r\n' +
        'Upgrade: websocket\r\n' +
        'Connection: Upgrade\r\n' +
        `Sec-WebSocket-Accept: ${accept}\r\n\r\n`
    );

    const conn = new Conn(socket, req);
    conn.lastPong = Date.now();
    this.conns.add(conn);

    conn.on('message', (msg) => {
      if (msg && msg.type === 'pong') conn.lastPong = Date.now();
      this.emit('message', conn, msg, url);
    });
    conn.on('close', () => {
      this.conns.delete(conn);
      if (conn.userId) {
        const set = this.byUser.get(conn.userId);
        if (set) {
          set.delete(conn);
          if (!set.size) {
            this.byUser.delete(conn.userId);
            this.emit('offline', conn.userId);
          }
        }
      }
      this.emit('connectionClosed', conn);
    });

    // 鉴权交给外层：conn.meta.token
    conn.meta = { token: url.searchParams.get('token') || '' };
    this.emit('connection', conn);
  }

  bind(conn, userId) {
    conn.userId = userId;
    if (!this.byUser.has(userId)) this.byUser.set(userId, new Set());
    this.byUser.get(userId).add(conn);
  }

  isOnline(userId) {
    return this.byUser.has(userId);
  }

  toUser(userId, obj) {
    const set = this.byUser.get(userId);
    if (!set) return 0;
    let n = 0;
    for (const c of set) if (c.send(obj)) n++;
    return n;
  }

  toChat(memberIds, obj, exceptUserId = null) {
    const seen = new Set();
    for (const uid of memberIds) {
      if (uid === exceptUserId || seen.has(uid)) continue;
      seen.add(uid);
      this.toUser(uid, obj);
    }
  }

  broadcast(obj) {
    for (const c of this.conns) c.send(obj);
  }
}

module.exports = { WsServer, frame };
