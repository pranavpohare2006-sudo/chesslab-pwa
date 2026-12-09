import { parseFen, validateFen } from './chess-engine.js';

let pdfjsLibPromise = null;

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

export async function inspectPdfBuffer(arrayBuffer) {
  try {
    const pdfjs = await getPdfJs();
    const doc = await pdfjs.getDocument({ data: arrayBuffer.slice(0) }).promise;
    const pageCount = doc.numPages || 1;
    let firstPageText = '';
    try {
      const page = await doc.getPage(1);
      const tc = await page.getTextContent();
      firstPageText = tc.items.map((it) => it.str).join(' ').replace(/\s+/g, ' ').trim();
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
    const tc = await page.getTextContent();
    text = tc.items.map((it) => it.str).join(' ').replace(/\s+/g, ' ').trim();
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
        chapter: `Page ${pageNum} Scan`,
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
