import { createStarterData } from './starter-data.js';

const ACCOUNTS_KEY = 'chesslab_pwa_accounts_v1';
const SESSION_KEY = 'chesslab_pwa_session_v1';
const DATA_PREFIX = 'chesslab_pwa_data_v1_';
const IDB_NAME = 'ChessLabPwaFiles';
const IDB_STORE = 'pdfs';

function openIdb() {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(IDB_NAME, 1);
    req.onupgradeneeded = () => {
      if (!req.result.objectStoreNames.contains(IDB_STORE)) {
        req.result.createObjectStore(IDB_STORE);
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

export async function savePdfBuffer(bookId, arrayBuffer) {
  const db = await openIdb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(IDB_STORE, 'readwrite');
    tx.objectStore(IDB_STORE).put(arrayBuffer, bookId);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

export async function getPdfBuffer(bookId) {
  const db = await openIdb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(IDB_STORE, 'readonly');
    const req = tx.objectStore(IDB_STORE).get(bookId);
    req.onsuccess = () => resolve(req.result || null);
    req.onerror = () => reject(req.error);
  });
}

export async function deletePdfBuffer(bookId) {
  try {
    const db = await openIdb();
    const tx = db.transaction(IDB_STORE, 'readwrite');
    tx.objectStore(IDB_STORE).delete(bookId);
  } catch {
    // Best-effort cleanup
  }
}

export async function hashPassword(password) {
  if (globalThis.crypto?.subtle) {
    const bytes = new TextEncoder().encode(`chesslab_salt_${password}`);
    const digest = await crypto.subtle.digest('SHA-256', bytes);
    return Array.from(new Uint8Array(digest))
      .map((b) => b.toString(16).padStart(2, '0'))
      .join('');
  }
  return btoa(password);
}

export function getLocalAccounts() {
  try {
    return JSON.parse(localStorage.getItem(ACCOUNTS_KEY) || '{}');
  } catch {
    return {};
  }
}

export function saveLocalAccounts(accounts) {
  localStorage.setItem(ACCOUNTS_KEY, JSON.stringify(accounts));
}

export function getSessionUser() {
  try {
    return JSON.parse(localStorage.getItem(SESSION_KEY) || 'null');
  } catch {
    return null;
  }
}

export function setSessionUser(user) {
  if (!user) {
    localStorage.removeItem(SESSION_KEY);
  } else {
    localStorage.setItem(SESSION_KEY, JSON.stringify(user));
  }
}

export function loadUserData(uid, displayName = 'Chess Scholar') {
  const key = `${DATA_PREFIX}${uid}`;
  try {
    const raw = localStorage.getItem(key);
    if (raw) return JSON.parse(raw);
  } catch {
    // Fallback to starter seed
  }
  const starter = createStarterData();
  starter.profile.displayName = displayName || 'Chess Scholar';
  saveUserData(uid, starter);
  return starter;
}

export function saveUserData(uid, data) {
  localStorage.setItem(`${DATA_PREFIX}${uid}`, JSON.stringify(data));
}

export function getGeminiBrowserKey() {
  return localStorage.getItem('chesslab_pwa_gemini_key') || '';
}

export function setGeminiBrowserKey(key) {
  const clean = String(key || '').trim();
  if (!clean) localStorage.removeItem('chesslab_pwa_gemini_key');
  else localStorage.setItem('chesslab_pwa_gemini_key', clean);
}
