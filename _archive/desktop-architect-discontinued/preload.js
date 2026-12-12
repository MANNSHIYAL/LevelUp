'use strict';
const { contextBridge, ipcRenderer } = require('electron');

const call = (name, arg) => ipcRenderer.invoke('arch:' + name, arg);

contextBridge.exposeInMainWorld('architect', {
  getState: () => call('getState'),
  setPassword: (pw) => call('setPassword', pw),
  login: (pw) => call('login', pw),
  lock: () => call('lock'),
  touch: () => call('touch'),
  changePassword: (oldPw, newPw) => call('changePassword', { oldPw, newPw }),
  pair: (host, port, code) => call('pair', { host, port, code }),
  setAddress: (host, port) => call('setAddress', { host, port }),
  status: () => call('status'),
  apply: (cfg) => call('apply', cfg),
  unpair: () => call('unpair'),
  forget: () => call('forget'),
  cancelEmergency: () => call('cancelEmergency'),
  onLocked: (cb) => ipcRenderer.on('arch:locked', () => cb()),
});
