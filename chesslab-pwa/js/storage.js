import { createStarterData } from './starter-data.js';

const ACCOUNTS_KEY = 'chesslab_pwa_accounts_v1';
const SESSION_KEY = 'chesslab_pwa_session_v1';
const DATA_PREFIX = 'chesslab_pwa_data_v1_';
const IDB_NAME = 'ChessLabPwaFiles';
const IDB_VERSION = 2;
const IDB_STORE = 'pdfs';
const IDB_INDEX_STORE = 'book_indexes';

const memoryStorage = new Map();

function safeGetItem(key) {
  try {
    return globalThis.localStorage?.getItem(key) ?? memoryStorage.get(key) ?? null;
  } catch {
    return memoryStorage.get(key) ?? null;
  }
}

function safeSetItem(key, value) {
  const str = String(value);
  memoryStorage.set(key, str);
  try {
    globalThis.localStorage?.setItem(key, str);
  } catch {
    // Fallback cleanly to in-memory storage when browser blocks storage
  }
}

function safeRemoveItem(key) {
  memoryStorage.delete(key);
  try {
    globalThis.localStorage?.removeItem(key);
  } catch {
    // Ignore restricted storage errors
  }
}

function openIdb() {
  return new Promise((resolve, reject) => {
    if (!globalThis.indexedDB) {
      reject(new Error('IndexedDB unavailable'));
      return;
    }
    const req = indexedDB.open(IDB_NAME, IDB_VERSION);
    req.onupgradeneeded = () => {
      if (!req.result.objectStoreNames.contains(IDB_STORE)) {
        req.result.createObjectStore(IDB_STORE);
      }
      if (!req.result.objectStoreNames.contains(IDB_INDEX_STORE)) {
        req.result.createObjectStore(IDB_INDEX_STORE);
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

export async function saveBookIndex(bookId, indexObj) {
  try {
    const db = await openIdb();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(IDB_INDEX_STORE, 'readwrite');
      tx.objectStore(IDB_INDEX_STORE).put(indexObj, bookId);
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error);
    });
  } catch {
    // Best-effort IndexedDB index save
  }
}

export async function getBookIndex(bookId) {
  try {
    const db = await openIdb();
    return new Promise((resolve, reject) => {
      const tx = db.transaction(IDB_INDEX_STORE, 'readonly');
      const req = tx.objectStore(IDB_INDEX_STORE).get(bookId);
      req.onsuccess = () => resolve(req.result || null);
      req.onerror = () => reject(req.error);
    });
  } catch {
    return null;
  }
}

export async function deleteBookIndex(bookId) {
  try {
    const db = await openIdb();
    const tx = db.transaction(IDB_INDEX_STORE, 'readwrite');
    tx.objectStore(IDB_INDEX_STORE).delete(bookId);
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
  return btoa(unescape(encodeURIComponent(password)));
}

export function getLocalAccounts() {
  try {
    const parsed = JSON.parse(safeGetItem(ACCOUNTS_KEY) || '{}');
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {};
  } catch {
    return {};
  }
}

export function saveLocalAccounts(accounts) {
  safeSetItem(ACCOUNTS_KEY, JSON.stringify(accounts));
}

export function getSessionUser() {
  try {
    const parsed = JSON.parse(safeGetItem(SESSION_KEY) || 'null');
    return parsed && typeof parsed === 'object' && parsed.uid ? parsed : null;
  } catch {
    return null;
  }
}

export function setSessionUser(user) {
  if (!user) safeRemoveItem(SESSION_KEY);
  else safeSetItem(SESSION_KEY, JSON.stringify(user));
}

function sanitizeBook(b) {
  if (!b || typeof b !== 'object') return b;
  const chapters = Array.isArray(b.chapters)
    ? b.chapters.filter((c) => !(c?.concept === 'PDF Text Stream' && c?.title === 'Ch. 1: Extracted Opening Pages'))
    : [];
  return { ...b, chapters };
}

function normalizeUserData(raw, displayName) {
  const starter = createStarterData();
  if (!raw || typeof raw !== 'object') {
    starter.profile.displayName = displayName || starter.profile.displayName;
    return starter;
  }
  return {
    profile: {
      ...starter.profile,
      ...(raw.profile && typeof raw.profile === 'object' ? raw.profile : {}),
      displayName: raw.profile?.displayName || displayName || starter.profile.displayName,
      weeklySolved: Array.isArray(raw.profile?.weeklySolved) && raw.profile.weeklySolved.length === 7
        ? raw.profile.weeklySolved
        : starter.profile.weeklySolved,
      ratingHistory: Array.isArray(raw.profile?.ratingHistory) && raw.profile.ratingHistory.length > 0
        ? raw.profile.ratingHistory
        : starter.profile.ratingHistory,
    },
    books: Array.isArray(raw.books) ? raw.books.map(sanitizeBook) : starter.books,
    diagrams: Array.isArray(raw.diagrams) ? raw.diagrams : starter.diagrams,
    puzzles: Array.isArray(raw.puzzles) && raw.puzzles.length > 0 ? raw.puzzles : starter.puzzles,
    bookmarks: Array.isArray(raw.bookmarks) ? raw.bookmarks : starter.bookmarks,
  };
}

export function loadUserData(uid, displayName = 'Chess Scholar') {
  const key = `${DATA_PREFIX}${uid}`;
  try {
    const raw = safeGetItem(key);
    if (raw) {
      return normalizeUserData(JSON.parse(raw), displayName);
    }
  } catch {
    // Fallback to starter seed
  }
  const starter = createStarterData();
  starter.profile.displayName = displayName || 'Chess Scholar';
  saveUserData(uid, starter);
  return starter;
}

export function saveUserData(uid, data) {
  safeSetItem(`${DATA_PREFIX}${uid}`, JSON.stringify(data));
}

export function getGeminiBrowserKey() {
  return safeGetItem('chesslab_pwa_gemini_key') || '';
}

export function setGeminiBrowserKey(key) {
  const clean = String(key || '').trim();
  if (!clean) safeRemoveItem('chesslab_pwa_gemini_key');
  else safeSetItem('chesslab_pwa_gemini_key', clean);
}
