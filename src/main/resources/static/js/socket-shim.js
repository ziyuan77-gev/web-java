/*
 * Minimal Socket.IO compatible client shim backed by a native WebSocket.
 *
 * The original Flask application used Flask-SocketIO together with the
 * socket.io 4.x browser client.  The Java rewrite speaks a very small JSON
 * protocol over a plain WebSocket (/ws) so the existing page scripts can keep
 * using the familiar `io()` / `socket.on()` / `socket.emit()` API:
 *
 *   client -> server : {"e":"event-name","d":<payload>,"a":<ack-id>}
 *   server -> client : {"e":"event-name","d":<payload>}
 *                      {"a":<ack-id>,"d":<payload>}      (acknowledgement)
 *
 * The shim also re-implements the handful of socket.io behaviours the pages
 * rely on: automatic connect, reconnect, `connect` / `disconnect` /
 * `connect_error` / `reconnect` events and emit-with-acknowledgement.
 */
(function (global) {
    'use strict';

    var ACK_TIMEOUT = 10000;

    function io(url, opts) {
        return new Socket(url, opts);
    }

    function Socket(url, opts) {
        this.opts = opts || {};
        this.listeners = {};        // event -> [fn]
        this.acks = {};             // ackId -> fn
        this.ackId = 0;
        this.connected = false;
        this.id = null;
        this.ws = null;
        this._closedByUser = false;
        this._reconnectAttempts = 0;

        if (typeof url === 'string' && url.length > 0) {
            this.url = url;
        } else {
            var scheme = (global.location.protocol === 'https:') ? 'wss://' : 'ws://';
            this.url = scheme + global.location.host + '/ws';
        }
        this._connect();
    }

    Socket.prototype._connect = function () {
        var self = this;
        var ws;
        try {
            ws = new WebSocket(this.url);
        } catch (e) {
            this._emitLocal('connect_error', e);
            this._scheduleReconnect();
            return;
        }
        this.ws = ws;

        ws.onopen = function () {
            self.connected = true;
            self._reconnectAttempts = 0;
            self._emitLocal('connect');
            if (self._reconnected) {
                self._emitLocal('reconnect', self._reconnectAttempts);
            }
        };

        ws.onmessage = function (evt) {
            var msg;
            try {
                msg = JSON.parse(evt.data);
            } catch (e) {
                return;
            }
            if (msg.a !== undefined && msg.a !== null) {
                var cb = self.acks[msg.a];
                if (cb) {
                    delete self.acks[msg.a];
                    cb(msg.d);
                }
                return;
            }
            if (msg.e) {
                self._emitLocal(msg.e, msg.d);
            }
        };

        ws.onerror = function (err) {
            self._emitLocal('connect_error', err);
        };

        ws.onclose = function () {
            var wasConnected = self.connected;
            self.connected = false;
            self.id = null;
            if (wasConnected) {
                self._emitLocal('disconnect', 'transport close');
            }
            if (!self._closedByUser) {
                self._scheduleReconnect();
            }
        };
    };

    Socket.prototype._scheduleReconnect = function () {
        var self = this;
        if (this._closedByUser) {
            return;
        }
        this._reconnectAttempts += 1;
        var delay = Math.min(1000 * this._reconnectAttempts, 5000);
        setTimeout(function () {
            if (!self._closedByUser && !self.connected) {
                self._reconnected = true;
                self._connect();
            }
        }, delay);
    };

    Socket.prototype._emitLocal = function (event, data) {
        var list = this.listeners[event];
        if (!list) {
            return;
        }
        list.slice().forEach(function (fn) {
            try {
                fn(data);
            } catch (e) {
                if (global.console) {
                    console.error('socket handler error for "' + event + '"', e);
                }
            }
        });
    };

    Socket.prototype.on = function (event, fn) {
        if (!this.listeners[event]) {
            this.listeners[event] = [];
        }
        this.listeners[event].push(fn);
        return this;
    };

    Socket.prototype.once = function (event, fn) {
        var self = this;
        function wrapper(data) {
            self.off(event, wrapper);
            fn(data);
        }
        return this.on(event, wrapper);
    };

    Socket.prototype.off = function (event, fn) {
        if (!event) {
            this.listeners = {};
            return this;
        }
        if (!fn) {
            delete this.listeners[event];
            return this;
        }
        var list = this.listeners[event];
        if (list) {
            var idx = list.indexOf(fn);
            if (idx >= 0) {
                list.splice(idx, 1);
            }
        }
        return this;
    };

    Socket.prototype.removeListener = Socket.prototype.off;

    Socket.prototype.emit = function (event, data, ack) {
        var payload = { e: event, d: (data === undefined ? null : data) };
        if (typeof ack === 'function') {
            this.ackId += 1;
            var id = this.ackId;
            this.acks[id] = ack;
            payload.a = id;
            var self = this;
            setTimeout(function () {
                if (self.acks[id]) {
                    delete self.acks[id];
                    ack({ success: false, error: 'timeout' });
                }
            }, ACK_TIMEOUT);
        }
        if (this.ws && this.ws.readyState === WebSocket.OPEN) {
            this.ws.send(JSON.stringify(payload));
        }
        return this;
    };

    Socket.prototype.disconnect = function () {
        this._closedByUser = true;
        if (this.ws) {
            this.ws.close();
        }
        return this;
    };

    Socket.prototype.connect = function () {
        this._closedByUser = false;
        if (!this.connected) {
            this._connect();
        }
        return this;
    };

    io.Socket = Socket;
    io.connect = io;
    global.io = io;
})(window);
