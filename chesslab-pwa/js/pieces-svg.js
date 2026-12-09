export const BOARD_THEMES = {
  OBSIDIAN: { label: 'Obsidian', light: '#3A4354', dark: '#1D232E', coord: '#9CA3AF' },
  WALNUT: { label: 'Walnut', light: '#C8A882', dark: '#7A5438', coord: '#F4F6FA' },
  EMERALD: { label: 'Tournament', light: '#EEEED2', dark: '#4B7355', coord: '#1D232E' },
  SLATE: { label: 'Arctic Slate', light: '#B8C4D4', dark: '#54647A', coord: '#111318' },
};

export const PIECE_STYLES = {
  STAUNTON: 'Staunton',
  NEO: 'Neo',
  CLASSIC: 'Classic',
};

export function pieceSvgMarkup(piece, style = 'STAUNTON') {
  if (!piece) return '';
  const isWhite = piece.c === 'w';
  const fill = isWhite ? '#F6F7FB' : '#181C24';
  const stroke = isWhite ? '#202632' : '#CBD5E1';
  const accent = isWhite ? '#CBD5E1' : '#64748B';
  const sw = style === 'NEO' ? '2.2' : '2.6';

  let body = '';
  switch (piece.t) {
    case 'P':
      body = `
        <circle cx="22.5" cy="14" r="5.2" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>
        <path d="M16.5 22 C16.5 18.8 28.5 18.8 28.5 22 C26.5 25 27.5 31 32 35 L13 35 C17.5 31 18.5 25 16.5 22 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <rect x="11" y="35" width="23" height="4" rx="1.8" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>
      `;
      break;
    case 'R':
      body = `
        <path d="M12 10 L16 10 L16 13.5 L20 13.5 L20 10 L25 10 L25 13.5 L29 13.5 L29 10 L33 10 L33 17 L12 17 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <path d="M15 17 L30 17 L28.5 32 L16.5 32 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <rect x="11" y="32" width="23" height="7" rx="1.8" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>
      `;
      break;
    case 'N':
      body = `
        <path d="M14 35 L32 35 L31 23 C31 15 26 10 21 9 L19.5 6.5 L17.5 9.5 L11.5 16 C10.5 17.5 11.5 21 14 21.5 L19 19.5 C19.5 23 16 26.5 14 35 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <circle cx="17" cy="14.5" r="1.4" fill="${stroke}"/>
        <rect x="11" y="35" width="23" height="4" rx="1.8" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>
      `;
      break;
    case 'B':
      body = `
        <circle cx="22.5" cy="8.5" r="2.8" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>
        <path d="M22.5 11.5 C16.5 15.5 15 24 17 29.5 L28 29.5 C30 24 28.5 15.5 22.5 11.5 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <line x1="22.5" y1="17" x2="22.5" y2="24" stroke="${accent}" stroke-width="2.2" stroke-linecap="round"/>
        <line x1="19" y1="20.5" x2="26" y2="20.5" stroke="${accent}" stroke-width="2.2" stroke-linecap="round"/>
        <path d="M14.5 29.5 L30.5 29.5 L32.5 35 L12.5 35 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <rect x="10.5" y="35" width="24" height="4" rx="1.8" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>
      `;
      break;
    case 'Q':
      body = `
        <circle cx="9" cy="13" r="2.2" fill="${fill}" stroke="${stroke}" stroke-width="1.8"/>
        <circle cx="15.5" cy="9.5" r="2.2" fill="${fill}" stroke="${stroke}" stroke-width="1.8"/>
        <circle cx="22.5" cy="8" r="2.4" fill="${fill}" stroke="${stroke}" stroke-width="1.8"/>
        <circle cx="29.5" cy="9.5" r="2.2" fill="${fill}" stroke="${stroke}" stroke-width="1.8"/>
        <circle cx="36" cy="13" r="2.2" fill="${fill}" stroke="${stroke}" stroke-width="1.8"/>
        <path d="M9.5 15.5 L14.5 27 L30.5 27 L35.5 15.5 L29.5 22 L28.5 12 L23.5 21 L22.5 10.5 L21.5 21 L16.5 12 L15.5 22 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <path d="M13.5 27 L31.5 27 L33 35 L12 35 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <rect x="10.5" y="35" width="24" height="4" rx="1.8" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>
      `;
      break;
    case 'K':
      body = `
        <line x1="22.5" y1="5.5" x2="22.5" y2="13.5" stroke="${stroke}" stroke-width="2.6" stroke-linecap="round"/>
        <line x1="18.5" y1="9" x2="26.5" y2="9" stroke="${stroke}" stroke-width="2.6" stroke-linecap="round"/>
        <path d="M13 28.5 C10 21 15 14 22.5 15 C30 14 35 21 32 28.5 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <path d="M13 28.5 L32 28.5 L33.5 35 L11.5 35 Z" fill="${fill}" stroke="${stroke}" stroke-width="${sw}" stroke-linejoin="round"/>
        <rect x="10.5" y="35" width="24" height="4" rx="1.8" fill="${fill}" stroke="${stroke}" stroke-width="${sw}"/>
      `;
      break;
  }
  return `<svg class="piece-svg" viewBox="0 0 45 45" xmlns="http://www.w3.org/2000/svg" aria-label="${isWhite ? 'White' : 'Black'} ${piece.t}">${body}</svg>`;
}
