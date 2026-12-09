import { parseFen, parseSanOrUci, validateFen } from './chess-engine.js';

let pdfjsLibPromise = null;
let tesseractPromise = null;

async function getPdfJs() {
  if (!pdfjsLibPromise) {
    pdfjsLibPromise = import('https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.8.69/pdf.min.mjs')
      .then((mod) => {
        mod.GlobalWorkerOptions.workerSrc =
          'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.8.69/pdf.worker.min.mjs';
        return mod;
      });
  }
  return pdfjsLibPromise;
}

async function getTesseractWorker() {
  if (typeof document === 'undefined') {
    throw new Error('Browser DOM unavailable for client-side OCR.');
  }
  if (!tesseractPromise) {
    tesseractPromise = new Promise((resolve, reject) => {
      if (globalThis.Tesseract?.createWorker) {
        resolve(globalThis.Tesseract);
        return;
      }
      const script = document.createElement('script');
      script.src = 'https://cdn.jsdelivr.net/npm/tesseract.js@5/dist/tesseract.min.js';
      script.async = true;
      script.onload = () => {
        if (globalThis.Tesseract?.createWorker) resolve(globalThis.Tesseract);
        else reject(new Error('Tesseract.js loaded without createWorker API.'));
      };
      script.onerror = () => reject(new Error('Failed to load Tesseract.js OCR library from CDN.'));
      document.head.appendChild(script);
    });
  }
  const T = await tesseractPromise;
  return T.createWorker('eng');
}

export async function extractTextLinesFromPage(page) {
  const tc = await page.getTextContent();
  const lines = [];
  let current = '';
  let lastY = null;

  for (const item of tc.items || []) {
    const str = String(item.str || '');
    const y = Array.isArray(item.transform) ? item.transform[5] : null;
    if (lastY !== null && y !== null && Math.abs(y - lastY) > 4 && current.trim()) {
      lines.push(current.replace(/\s+/g, ' ').trim());
      current = '';
    }
    if (str) {
      current += (current && !current.endsWith(' ') && !str.startsWith(' ') ? ' ' : '') + str;
    }
    if (item.hasEOL && current.trim()) {
      lines.push(current.replace(/\s+/g, ' ').trim());
      current = '';
    }
    if (y !== null) lastY = y;
  }
  if (current.trim()) lines.push(current.replace(/\s+/g, ' ').trim());
  return {
    lines,
    text: lines.join('\n').trim(),
  };
}

function cleanConceptSnippet(lines, skipTitle = '') {
  const skipLower = skipTitle.toLowerCase();
  const candidates = lines.filter((l) => l.length >= 16 && l.toLowerCase() !== skipLower);
  const joined = candidates.slice(0, 3).join(' ').replace(/\s+/g, ' ').trim();
  return joined ? joined.slice(0, 160) : 'Extracted page content';
}

export function parseTableOfContents(pages, totalPages) {
  if (!Array.isArray(pages) || pages.length === 0) return [];
  const limit = Math.max(totalPages || pages.length, pages.length);
  const tocCandidates = [];
  const seen = new Set();

  // Inspect early pages (or any page containing "Contents") for real TOC lines
  const candidatePages = pages.filter(
    (pg) => pg.pageNumber <= 14 && (pg.lines || []).length > 0
  );

  for (const pg of candidatePages) {
    const hasTocHeader = /\b(table of contents|contents)\b/i.test(pg.text || '');
    for (const line of pg.lines || []) {
      const m = line.match(/^(.{4,75}?)\s*(?:\.{2,}|[-–_]{2,}|\s{2,})\s*(\d{1,4})$/);
      if (!m) continue;
      if (!hasTocHeader && !/^(?:chapter|part|section|lesson|\d+\.)/i.test(m[1])) continue;
      const title = m[1].replace(/\.+$/, '').trim();
      const pageNum = parseInt(m[2], 10);
      if (pageNum < 1 || pageNum > limit) continue;
      const norm = title.toLowerCase();
      if (seen.has(norm) || /^(page|contents|index)$/i.test(title)) continue;
      seen.add(norm);
      const targetPg = pages.find((p) => p.pageNumber === pageNum);
      tocCandidates.push({
        title,
        startPage: pageNum,
        endPage: pageNum,
        concept: targetPg?.lines?.length ? cleanConceptSnippet(targetPg.lines, title) : `Listed in Contents (p.${pg.pageNumber})`,
        source: 'TABLE_OF_CONTENTS',
      });
    }
  }

  if (tocCandidates.length < 2) return [];
  tocCandidates.sort((a, b) => a.startPage - b.startPage);
  for (let i = 0; i < tocCandidates.length; i++) {
    const nextStart = tocCandidates[i + 1]?.startPage;
    tocCandidates[i].endPage = nextStart && nextStart > tocCandidates[i].startPage
      ? nextStart - 1
      : limit;
  }
  return tocCandidates;
}

export function detectChaptersFromPages(pages) {
  if (!Array.isArray(pages) || pages.length === 0) return [];
  const raw = [];
  const seenTitles = new Set();

  const headingRegex = /^(?:(?:chapter|chap\.?|part|section|lesson|unit)\s+(?:[ivxlcdm]+|\d+)(?:[:.\s-]+.*)?|(?:introduction|preface|foreword|conclusion|solutions|answers|exercises|bibliography))$/i;

  for (const pg of pages) {
    if (!pg.lines || pg.lines.length === 0) continue;
    for (const line of pg.lines.slice(0, 8)) {
      const trimmed = line.replace(/\s+/g, ' ').trim();
      if (trimmed.length < 4 || trimmed.length > 90) continue;
      if (headingRegex.test(trimmed)) {
        const norm = trimmed.toLowerCase();
        if (!seenTitles.has(norm)) {
          seenTitles.add(norm);
          raw.push({
            title: trimmed,
            startPage: pg.pageNumber,
            endPage: pg.pageNumber,
            concept: cleanConceptSnippet(pg.lines, trimmed),
            source: 'TEXT_HEADING',
          });
          break;
        }
      }
    }
  }

  for (let i = 0; i < raw.length; i++) {
    const nextStart = raw[i + 1]?.startPage;
    raw[i].endPage = nextStart && nextStart > raw[i].startPage
      ? nextStart - 1
      : pages[pages.length - 1].pageNumber;
  }
  return raw;
}

async function resolveOutlineDestPage(doc, dest) {
  try {
    let resolved = dest;
    if (typeof resolved === 'string') resolved = await doc.getDestination(resolved);
    if (Array.isArray(resolved) && resolved[0]) {
      const idx = await doc.getPageIndex(resolved[0]);
      if (Number.isInteger(idx) && idx >= 0) return idx + 1;
    }
  } catch {
    // Ignore unresolvable outline destination
  }
  return null;
}

async function extractOutlineChapters(doc, pages) {
  try {
    const outline = await doc.getOutline();
    if (!Array.isArray(outline) || outline.length === 0) return [];
    const items = [];
    for (const entry of outline.slice(0, 50)) {
      const title = String(entry?.title || '').replace(/\s+/g, ' ').trim();
      if (!title) continue;
      const pageNum = await resolveOutlineDestPage(doc, entry.dest);
      if (pageNum) {
        const pg = pages.find((p) => p.pageNumber === pageNum);
        items.push({
          title,
          startPage: pageNum,
          endPage: pageNum,
          concept: pg?.lines?.length ? cleanConceptSnippet(pg.lines, title) : `PDF Outline (p.${pageNum})`,
          source: 'PDF_OUTLINE',
        });
      }
    }
    items.sort((a, b) => a.startPage - b.startPage);
    for (let i = 0; i < items.length; i++) {
      const nextStart = items[i + 1]?.startPage;
      items[i].endPage = nextStart && nextStart > items[i].startPage
        ? nextStart - 1
        : doc.numPages;
    }
    return items;
  } catch {
    return [];
  }
}

export function extractExercisesFromPages(pages, bookTitle, bookId, chapters = []) {
  const exercises = [];
  const exHeaderRe = /\b(Exercise|Problem|Test|Example|No\.?)\s*#?\s*(\d{1,4})\b/i;
  const fenRe = /\b(?:[pnbrqkPNBRQK1-8]{1,8}\/){7}[pnbrqkPNBRQK1-8]{1,8}\s+[wb]\s+(?:K?Q?k?q?|-)\s+(?:[a-h][36]|-)(?:\s+\d+\s+\d+)?\b/;
  const solMoveRe = /\b(?:Solution|Answer)[:.\s]+(?:\d+\.\s*)?((?:O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?)(?:\s+(?:\d+\.{1,3}\s*)?(?:O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?))*)/i;

  for (const pg of pages) {
    if (!pg.text || pg.text.trim().length < 20) continue;
    const headerHit = pg.text.match(exHeaderRe);
    const hasSolutionBlock = /\b(Solution|Answer)s?\b/i.test(pg.text);
    const fenHit = pg.text.match(fenRe);
    if (!headerHit && !hasSolutionBlock && !fenHit) continue;

    const ch = chapters.find((c) => pg.pageNumber >= c.startPage && pg.pageNumber <= c.endPage);
    const solMatch = pg.text.match(solMoveRe);
    const solMoves = solMatch
      ? solMatch[1].split(/\s+/).filter((t) => t && !/^\d+\.+$/.test(t)).slice(0, 8)
      : [];
    const side = /\bblack to (?:move|play)\b/i.test(pg.text) ? 'b' : 'w';
    const rawFen = fenHit ? (fenHit[0].split(/\s+/).length >= 6 ? fenHit[0] : `${fenHit[0]} 0 1`) : '';
    const validFen = rawFen && validateFen(rawFen).valid ? rawFen : '';
    let verifiedMoves = [];
    if (validFen && solMoves.length) {
      const b = parseFen(validFen);
      if (b && parseSanOrUci(b, solMoves[0])) {
        verifiedMoves = solMoves;
      }
    }

    exercises.push({
      id: `ex_${bookId}_${pg.pageNumber}_${exercises.length}`,
      bookId,
      bookTitle,
      chapter: ch ? ch.title : `Page ${pg.pageNumber}`,
      pageNumber: pg.pageNumber,
      puzzleNumber: headerHit ? `${headerHit[1]} #${headerHit[2]}` : `Page ${pg.pageNumber} Exercise`,
      fen: validFen,
      sideToMove: side,
      solutionMoves: verifiedMoves,
      rawSolutionText: solMatch ? solMatch[0].slice(0, 220) : '',
      extractedText: pg.text.replace(/\s+/g, ' ').trim().slice(0, 360),
      source: pg.source || 'TEXT_LAYER',
      verified: Boolean(validFen && verifiedMoves.length),
    });
    if (exercises.length >= 60) break;
  }
  return exercises;
}

async function runOcrOnDocPages(doc, targetPageNums, onProgress = null) {
  const results = new Map();
  let ocrError = null;
  let worker = null;
  let canvas = null;
  try {
    worker = await getTesseractWorker();
    canvas = document.createElement('canvas');
    const ctx = canvas.getContext('2d');
    for (let i = 0; i < targetPageNums.length; i++) {
      const p = targetPageNums[i];
      try {
        const page = await doc.getPage(p);
        const vp = page.getViewport({ scale: 1.8 });
        canvas.width = Math.round(vp.width);
        canvas.height = Math.round(vp.height);
        await page.render({ canvasContext: ctx, viewport: vp }).promise;
        const { data } = await worker.recognize(canvas);
        const rawText = String(data?.text || '').trim();
        const lines = rawText
          .split(/\r?\n/)
          .map((l) => l.replace(/\s+/g, ' ').trim())
          .filter(Boolean);
        results.set(p, { text: lines.join('\n'), lines });
      } catch (err) {
        if (!ocrError) ocrError = err?.message || 'Page OCR failed.';
      }
      onProgress?.(`OCR scanned page ${p} (${i + 1}/${targetPageNums.length})...`);
    }
  } catch (err) {
    ocrError = err?.message || 'OCR engine unavailable.';
  } finally {
    try {
      await worker?.terminate();
    } catch {
      // Ignore cleanup error
    }
    if (canvas) {
      canvas.width = 0;
      canvas.height = 0;
    }
  }
  return { results, ocrError };
}

function selectInitialOcrPages(pageCount, emptyPageNums) {
  if (emptyPageNums.length <= 16) return emptyPageNums;
  const chosen = new Set(emptyPageNums.slice(0, 12));
  const step = Math.max(1, Math.floor((emptyPageNums.length - 12) / 4));
  for (let i = 12; i < emptyPageNums.length && chosen.size < 16; i += step) {
    chosen.add(emptyPageNums[i]);
  }
  return Array.from(chosen).sort((a, b) => a - b);
}

function finalizeBookSignals(pages, docOutlineChapters, bookTitle, bookId, totalPages) {
  const tocChapters = parseTableOfContents(pages, totalPages);
  const headingChapters = detectChaptersFromPages(pages);
  let chapters = docOutlineChapters.length ? docOutlineChapters : tocChapters.length ? tocChapters : headingChapters;

  const diagrams = [];
  const detectedMoves = [];
  let totalChars = 0;
  let readablePages = 0;
  let ocrPagesCount = 0;

  for (const pg of pages) {
    const chCount = (pg.text || '').replace(/\s+/g, '').length;
    totalChars += chCount;
    if (chCount >= 20) readablePages += 1;
    if (pg.source === 'OCR' && chCount >= 20) ocrPagesCount += 1;
    const sig = extractChessSignalsFromText(pg.text, bookTitle, bookId, pg.pageNumber);
    if (sig.diagrams.length && diagrams.length < 40) diagrams.push(...sig.diagrams);
    if (sig.detectedMoves.length && detectedMoves.length < 120) {
      sig.detectedMoves.forEach((mv) => detectedMoves.push({ pageNumber: pg.pageNumber, move: mv }));
    }
  }

  const exercises = extractExercisesFromPages(pages, bookTitle, bookId, chapters);
  const unscannedPages = pages.filter((p) => p.source === 'UNSCANNED').map((p) => p.pageNumber);

  return {
    chapters,
    diagrams,
    detectedMoves,
    exercises,
    totalChars,
    readablePages,
    ocrPagesCount,
    unscannedPages,
    isScannedLikely: totalPages > 0 && readablePages === 0,
  };
}

export async function extractBookIndexFromBuffer(arrayBuffer, bookTitle, bookId, onProgress = null) {
  if (!arrayBuffer || arrayBuffer.byteLength === 0) {
    return {
      ok: false,
      errorReason: 'PDF binary buffer is empty or missing from IndexedDB.',
      pageCount: 0,
      totalChars: 0,
      readablePages: 0,
      pages: [],
      chapters: [],
      diagrams: [],
      exercises: [],
      detectedMoves: [],
      unscannedPages: [],
    };
  }

  try {
    const pdfjs = await getPdfJs();
    const doc = await pdfjs.getDocument({ data: arrayBuffer.slice(0) }).promise;
    const pageCount = doc.numPages || 0;
    const pages = [];
    const emptyPageNums = [];

    for (let p = 1; p <= pageCount; p++) {
      try {
        const page = await doc.getPage(p);
        const { lines, text } = await extractTextLinesFromPage(page);
        const charCount = text.replace(/\s+/g, '').length;
        if (charCount >= 20) {
          pages.push({ pageNumber: p, text, lines, source: 'TEXT_LAYER' });
        } else {
          pages.push({ pageNumber: p, text, lines, source: 'UNSCANNED' });
          emptyPageNums.push(p);
        }
      } catch {
        pages.push({ pageNumber: p, text: '', lines: [], source: 'UNSCANNED' });
        emptyPageNums.push(p);
      }
      if (onProgress && (p % 10 === 0 || p === pageCount)) {
        onProgress(`Extracting PDF text (${p}/${pageCount})...`);
      }
    }

    let ocrError = null;
    if (emptyPageNums.length > 0 && typeof document !== 'undefined') {
      const targetOcr = selectInitialOcrPages(pageCount, emptyPageNums);
      onProgress?.(`Scanned pages detected — running OCR on ${targetOcr.length} key page(s)...`);
      const ocrOut = await runOcrOnDocPages(doc, targetOcr, onProgress);
      ocrError = ocrOut.ocrError;
      for (const [pNum, ocrData] of ocrOut.results.entries()) {
        const pg = pages.find((x) => x.pageNumber === pNum);
        if (pg && ocrData.text) {
          pg.text = ocrData.text;
          pg.lines = ocrData.lines;
          pg.source = 'OCR';
        }
      }
    }

    const docOutlineChapters = await extractOutlineChapters(doc, pages);
    const fin = finalizeBookSignals(pages, docOutlineChapters, bookTitle, bookId, pageCount);

    return {
      ok: true,
      indexVersion: 3,
      bookId,
      bookTitle,
      pageCount,
      pages,
      ocrError,
      indexedAt: Date.now(),
      ...fin,
    };
  } catch (err) {
    return {
      ok: false,
      errorReason: err?.message || 'PDF.js could not extract text from this PDF.',
      pageCount: 0,
      totalChars: 0,
      readablePages: 0,
      pages: [],
      chapters: [],
      diagrams: [],
      exercises: [],
      detectedMoves: [],
      unscannedPages: [],
    };
  }
}

export async function ocrAdditionalPages(arrayBuffer, existingIndex, targetPageNums, onProgress = null) {
  if (!arrayBuffer || !existingIndex?.ok || !targetPageNums?.length) return existingIndex;
  try {
    const pdfjs = await getPdfJs();
    const doc = await pdfjs.getDocument({ data: arrayBuffer.slice(0) }).promise;
    const validTargets = targetPageNums.filter((p) => p >= 1 && p <= doc.numPages);
    if (!validTargets.length) return existingIndex;

    const { results, ocrError } = await runOcrOnDocPages(doc, validTargets, onProgress);
    const pages = existingIndex.pages.map((pg) => {
      const hit = results.get(pg.pageNumber);
      if (hit && hit.text) {
        return { ...pg, text: hit.text, lines: hit.lines, source: 'OCR' };
      }
      return pg;
    });
    const docOutlineChapters = await extractOutlineChapters(doc, pages);
    const fin = finalizeBookSignals(pages, docOutlineChapters, existingIndex.bookTitle, existingIndex.bookId, doc.numPages);

    return {
      ...existingIndex,
      indexVersion: 3,
      pages,
      ocrError: ocrError || existingIndex.ocrError,
      indexedAt: Date.now(),
      ...fin,
    };
  } catch (err) {
    return { ...existingIndex, ocrError: err?.message || 'Additional OCR failed.' };
  }
}

export async function inspectPdfBuffer(arrayBuffer) {
  try {
    const pdfjs = await getPdfJs();
    const doc = await pdfjs.getDocument({ data: arrayBuffer.slice(0) }).promise;
    const pageCount = doc.numPages || 1;
    let firstPageText = '';
    try {
      const page = await doc.getPage(1);
      const { text } = await extractTextLinesFromPage(page);
      firstPageText = text.replace(/\s+/g, ' ').trim();
    } catch {
      firstPageText = '';
    }
    return { pageCount, firstPageText };
  } catch {
    return { pageCount: 1, firstPageText: '' };
  }
}

export async function renderPdfPageToCanvas(arrayBuffer, pageNumber, canvas, zoom = 1.0) {
  const pdfjs = await getPdfJs();
  const doc = await pdfjs.getDocument({ data: arrayBuffer.slice(0) }).promise;
  const clamped = Math.max(1, Math.min(pageNumber, doc.numPages));
  const page = await doc.getPage(clamped);
  const baseViewport = page.getViewport({ scale: 1.35 * zoom });
  const ctx = canvas.getContext('2d');
  canvas.width = Math.round(baseViewport.width);
  canvas.height = Math.round(baseViewport.height);
  await page.render({ canvasContext: ctx, viewport: baseViewport }).promise;

  let text = '';
  try {
    const extracted = await extractTextLinesFromPage(page);
    text = extracted.text.replace(/\s+/g, ' ').trim();
  } catch {
    text = '';
  }
  return { numPages: doc.numPages, pageNumber: clamped, extractedText: text };
}

export function extractChessSignalsFromText(text, bookTitle, bookId, pageNum = 1) {
  const clean = String(text || '');
  const fenPattern = /\b(?:[pnbrqkPNBRQK1-8]{1,8}\/){7}[pnbrqkPNBRQK1-8]{1,8}\s+[wb]\s+(?:K?Q?k?q?|-)\s+(?:[a-h][36]|-)(?:\s+\d+\s+\d+)?\b/g;
  const movePattern = /\b\d+\.\s*(?:O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?)/g;

  const fenMatches = clean.match(fenPattern) || [];
  const moveMatches = clean.match(movePattern) || [];
  const diagrams = [];

  fenMatches.slice(0, 4).forEach((rawFen, i) => {
    const normalized = rawFen.split(/\s+/).length >= 6 ? rawFen : `${rawFen} 0 1`;
    const v = validateFen(normalized);
    if (v.valid) {
      diagrams.push({
        id: `diag_${bookId}_${pageNum}_${i}`,
        bookId,
        bookTitle,
        chapter: `Page ${pageNum} (Extracted)`,
        pageNumber: pageNum,
        diagramLabel: `Extracted FEN #${i + 1} (p.${pageNum})`,
        fen: normalized,
        sideToMove: parseFen(normalized)?.turn || 'w',
        classification: 'POSITION',
        confidence: 92,
        verified: true,
        openingName: 'Extracted PDF Position',
        extractedText: clean.slice(0, 320),
        notes: 'Detected directly from PDF text stream.',
      });
    }
  });

  return {
    diagrams,
    detectedMoves: moveMatches.slice(0, 16),
  };
}
