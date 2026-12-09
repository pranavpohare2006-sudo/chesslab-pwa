// Optional Firebase Web App configuration for ChessLab 2.0 PWA.
// Obtain your Web App keys from Firebase Console -> Project Settings -> Your apps -> Add Web app.
// Alternatively, paste your Web config JSON directly inside Settings -> Cloud Sync on your phone.
export const DEFAULT_FIREBASE_WEB_CONFIG = {
  apiKey: '',
  authDomain: 'gen-lang-client-0435220198.firebaseapp.com',
  projectId: 'gen-lang-client-0435220198',
  storageBucket: 'gen-lang-client-0435220198.firebasestorage.app',
  messagingSenderId: '806346830442',
  appId: '',
};

export const FIRESTORE_DATABASE_ID = 'ai-studio-android-chesslab-f55035d7-6c0b-48ef-9b6d-fdea5a9a3977';

export function getSavedFirebaseWebConfig() {
  try {
    const raw = localStorage.getItem('chesslab_pwa_firebase_config');
    if (raw) {
      const parsed = JSON.parse(raw);
      if (parsed?.apiKey && parsed?.appId) return parsed;
    }
  } catch {
    // Ignore parse error
  }
  if (DEFAULT_FIREBASE_WEB_CONFIG.apiKey && DEFAULT_FIREBASE_WEB_CONFIG.appId) {
    return DEFAULT_FIREBASE_WEB_CONFIG;
  }
  return null;
}

export function saveFirebaseWebConfig(cfg) {
  try {
    if (!cfg || !cfg.apiKey || !cfg.appId) {
      localStorage.removeItem('chesslab_pwa_firebase_config');
      return;
    }
    localStorage.setItem('chesslab_pwa_firebase_config', JSON.stringify(cfg));
  } catch {
    // Ignore storage quota / security errors
  }
}
