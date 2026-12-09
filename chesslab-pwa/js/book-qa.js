import { STARTING_FEN, analyzePosition, parseFen, parsePgnMoves, toFen, validateFen } from './chess-engine.js';

const STOP_WORDS = new Set([
  'the', 'and', 'for', 'with', 'that', 'this', 'from', 'about', 'what', 'which', 'where',
  'when', 'how', 'does', 'did', 'into', 'your', 'book', 'books', 'author', 'page', 'pages',
  'chapter', 'chapters', 'tell', 'explain', 'please', 'could', 'would', 'should', 'have',
  'has', 'are', 'was', 'were', 'can', 'give', 'show', 'find', 'summary', 'summarize',
  'main', 'concepts', 'taught', 'organized', 'chess', 'work', 'works', 'used', 'mean',
  'in', 'on', 'at', 'to', 'of', 'by', 'is', 'it', 'as', 'or', 'an', 'do', 'be', 'we', 'my', 'no', 'up', 'if', 'so',
]);

function tokenizeQuery(q) {
  return String(q || '')
    .toLowerCase()
    .replace(/[^a-z0-9+#=\-\s]/g, ' ')
    .split(/\s+/)
    .filter((t) => t.length >= 3 && !STOP_WORDS.has(t));
}

function escapeRegExp(str) {
  return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

export function extractRequestedPages(question) {
  const pages = new Set();
  const q = String(question || '');
  const rangeRe = /\b(?:pages?|pp?\.?)\s*(\d{1,4})\s*[-–to]+\s*(\d{1,4})\b/gi;
  let m;
  while ((m = rangeRe.exec(q)) !== null) {
    const a = Number(m[1]);
    const b = Number(m[2]);
    for (let p = Math.min(a, b); p <= Math.min(Math.max(a, b), a + 8); p++) {
      if (p >= 1) pages.add(p);
    }
  }
  const singleRe = /\b(?:page|pg|p\.?)\s*(\d{1,4})\b/gi;
  while ((m = singleRe.exec(q)) !== null) {
    const p = Number(m[1]);
    if (p >= 1) pages.add(p);
  }
  return Array.from(pages);
}

export function extractRequestedChapterNum(question) {
  const m = String(question || '').match(/\b(?:chapter|chap\.?|ch\.?|part|lesson)\s+(\d{1,3}|[ivxlcdm]+)\b/i);
  return m ? m[1].toLowerCase() : null;
}

function extractSnippetAroundTerms(text, terms, maxLen = 320) {
  const clean = String(text || '').replace(/\s+/g, ' ').trim();
  if (!clean) return '';
  const lower = clean.toLowerCase();
  let bestIdx = -1;
  for (const t of terms) {
    const idx = lower.indexOf(t);
    if (idx >= 0) {
      bestIdx = idx;
      break;
    }
  }
  if (bestIdx < 0) return clean.slice(0, maxLen) + (clean.length > maxLen ? '…' : '');
  const start = Math.max(0, bestIdx - 80);
  const end = Math.min(clean.length, start + maxLen);
  return (start > 0 ? '…' : '') + clean.slice(start, end).trim() + (end < clean.length ? '…' : '');
}

function findPositionInPageText(text) {
  const clean = String(text || '');
  const fenRe = /\b(?:[pnbrqkPNBRQK1-8]{1,8}\/){7}[pnbrqkPNBRQK1-8]{1,8}\s+[wb]\s+(?:K?Q?k?q?|-)\s+(?:[a-h][36]|-)(?:\s+\d+\s+\d+)?\b/;
  const fenHit = clean.match(fenRe);
  if (fenHit) {
    const normalized = fenHit[0].split(/\s+/).length >= 6 ? fenHit[0] : `${fenHit[0]} 0 1`;
    if (validateFen(normalized).valid) {
      return { fen: normalized, sourceType: 'EMBEDDED_FEN', label: 'Embedded FEN in page text' };
    }
  }
  const pgnSegRe = /(?:1\.\s*(?:O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?)(?:\s+(?:O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?))?(?:\s+\d+\.\s*(?:O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?)(?:\s+(?:O-O-O|O-O|[KQRBN]?[a-h]?[1-8]?x?[a-h][1-8](?:=[QRBN])?[+#]?))?){1,12})/;
  const pgnHit = clean.match(pgnSegRe);
  if (pgnHit) {
    const parsed = parsePgnMoves(pgnHit[0], STARTING_FEN);
    if (parsed && parsed.moves.length >= 2) {
      return {
        fen: toFen(parsed.board),
        pgnMoves: parsed.moves,
        sourceType: 'PARSED_PGN',
        label: `Derived from source moves (${parsed.moves.slice(0, 6).join(' ')})`,
      };
    }
  }
  return null;
}

export function retrieveRelevantPages(bookIndex, question, domain, chapters = []) {
  const pages = Array.isArray(bookIndex?.pages) ? bookIndex.pages : [];
  if (pages.length === 0) return [];

  const reqPages = extractRequestedPages(question);
  const reqChap = extractRequestedChapterNum(question);
  const qLower = String(question || '').toLowerCase();
  const terms = tokenizeQuery(question);
  const domainTerms = domain === 'Chapters' ? [] : tokenizeQuery(domain);
  const wantsExercise = /\b(exercise|puzzle|problem|solution|answer|test|quiz)\b/i.test(qLower) || domain === 'Exercises & Solutions';

  if (reqPages.length > 0) {
    const exact = pages.filter((pg) => reqPages.includes(pg.pageNumber));
    if (exact.length > 0) {
      return exact.map((pg) => ({
        pageNumber: pg.pageNumber,
        source: pg.source || 'TEXT_LAYER',
        text: pg.text || '',
        lines: pg.lines || [],
        snippet: pg.text?.trim()
          ? extractSnippetAroundTerms(pg.text, terms)
          : `[No extractable text on p.${pg.pageNumber} yet]`,
      }));
    }
  }

  let chapterRange = null;
  if (reqChap && chapters.length > 0) {
    const hit = chapters.find((c) => c.title.toLowerCase().includes(reqChap));
    if (hit) chapterRange = [hit.startPage, hit.endPage];
  }

  const scored = pages
    .filter((pg) => pg.text && pg.text.replace(/\s+/g, '').length > 0)
    .map((pg) => {
      const low = pg.text.toLowerCase();
      let score = 0;
      let matchedTerms = 0;
      if (chapterRange && pg.pageNumber >= chapterRange[0] && pg.pageNumber <= chapterRange[1]) {
        score += 35;
      }
      if (terms.length > 1 && low.includes(terms.slice(0, 3).join(' '))) score += 25;
      for (const t of terms) {
        const re = new RegExp(`\\b${escapeRegExp(t)}`, 'g');
        const hits = (low.match(re) || []).length;
        if (hits > 0) {
          matchedTerms += 1;
          score += 10 + Math.min(10, hits * 2);
        }
      }
      if (matchedTerms > 0 || chapterRange) {
        for (const dt of domainTerms) {
          if (low.includes(dt)) score += 3;
        }
      }
      if (wantsExercise && (matchedTerms > 0 || terms.length === 0) && /\b(exercise|problem|solution|answer|diagram|white to play|black to play)\b/i.test(low)) {
        score += 14;
      }
      return { page: pg, score };
    })
    .filter((x) => x.score >= 10);

  if (scored.length === 0) return [];
  scored.sort((a, b) => b.score - a.score || a.page.pageNumber - b.page.pageNumber);

  const minThreshold = Math.max(10, Math.floor(scored[0].score * 0.45));
  const top = scored.filter((x) => x.score >= minThreshold).slice(0, 4).map((x) => x.page);

  return top.map((pg) => ({
    pageNumber: pg.pageNumber,
    source: pg.source || 'TEXT_LAYER',
    text: pg.text,
    lines: pg.lines || [],
    snippet: extractSnippetAroundTerms(pg.text, terms),
  }));
}

function buildChapterSummaryResult(book, bookIndex, chapters, reqChap) {
  const pages = bookIndex?.pages || [];
  const exercises = bookIndex?.exercises || [];

  if (chapters.length === 0) {
    const readable = pages.filter((p) => p.text && p.text.trim().length >= 20).slice(0, 5);
    if (readable.length === 0) {
      return {
        sourceTag: 'Chapter structure not detected',
        citation: `${book.title} (${bookIndex?.pageCount || book.pageCount} pages)`,
        extracted: `Chapter structure not detected. No table of contents or readable text could be extracted from "${book.title}".${bookIndex?.ocrError ? ` OCR detail: ${bookIndex.ocrError}` : ''}`,
        explanation: 'Chapter structure not detected because zero readable text or OCR pages were recovered. Open the PDF Reader to inspect pages visually or retry OCR.',
        engineNote: '',
        citedPages: [book.currentPage || 1],
        offerPdfReader: true,
        actionPage: book.currentPage || 1,
      };
    }
    const citedPages = readable.map((p) => p.pageNumber);
    return {
      sourceTag: 'Chapter structure not detected',
      citation: `${book.title} • ${citedPages.map((p) => `p.${p}`).join(', ')}`,
      extracted: readable
        .map((p) => `[p.${p.pageNumber}${p.source === 'OCR' ? ' • OCR' : ''}] ${extractSnippetAroundTerms(p.text, [], 210)}`)
        .join('\n\n'),
      explanation: `Chapter structure not detected in the extracted pages of "${book.title}". To avoid inventing chapter titles, ChessLab retrieved verbatim text from indexed pages (${citedPages.map((p) => `p.${p}`).join(', ')}).${bookIndex?.unscannedPages?.length ? ` (${bookIndex.unscannedPages.length} unscanned page(s) remain — tap "OCR Next Pages" to scan more.)` : ''}`,
      engineNote: '',
      citedPages,
      offerPdfReader: true,
      actionPage: citedPages[0],
    };
  }

  const targetChapters = reqChap
    ? chapters.filter((c) => c.title.toLowerCase().includes(reqChap))
    : chapters.slice(0, 10);

  if (targetChapters.length === 0) {
    return {
      sourceTag: 'Chapter Not Found',
      citation: `${book.title}`,
      extracted: `Extracted chapters in "${book.title}": ${chapters.map((c) => `${c.title} (p.${c.startPage}-${c.endPage})`).join('; ')}`,
      explanation: `No chapter matching "${reqChap}" was found in "${book.title}". Select one of the verified chapters listed above.`,
      engineNote: '',
      citedPages: chapters.slice(0, 3).map((c) => c.startPage),
      offerPdfReader: true,
      actionPage: chapters[0]?.startPage || 1,
    };
  }

  const citedPages = [];
  const extractedLines = [];
  const summaryLines = [];

  for (const ch of targetChapters) {
    const chPages = pages.filter((p) => p.pageNumber >= ch.startPage && p.pageNumber <= ch.endPage && p.text?.trim());
    const chExercises = exercises.filter((e) => e.pageNumber >= ch.startPage && e.pageNumber <= ch.endPage);
    citedPages.push(ch.startPage);

    if (chPages.length > 0) {
      const sample = extractSnippetAroundTerms(chPages[0].text, [], 220);
      const tag = chPages[0].source === 'OCR' ? ' • OCR' : '';
      extractedLines.push(`• ${ch.title} (p.${ch.startPage}–${ch.endPage}${tag}): "${sample}"`);
      const exNote = chExercises.length ? ` Includes ${chExercises.length} extracted exercise(s).` : '';
      summaryLines.push(`${ch.title} (p.${ch.startPage}–${ch.endPage}): ${ch.concept || sample.slice(0, 110)}.${exNote}`);
    } else if (!book.hasLocalPdf) {
      extractedLines.push(`• ${ch.title} (p.${ch.startPage}–${ch.endPage}): ${ch.concept}`);
      summaryLines.push(`${ch.title} (p.${ch.startPage}–${ch.endPage}): ${ch.concept}.`);
    } else {
      extractedLines.push(`• ${ch.title} (p.${ch.startPage}–${ch.endPage}): Listed in contents (${ch.concept}); target pages not yet OCR-extracted.`);
      summaryLines.push(`${ch.title} (p.${ch.startPage}–${ch.endPage}): Chapter entry found in source contents; run OCR or open p.${ch.startPage} in PDF Reader for full text.`);
    }
  }

  return {
    sourceTag: 'Chapter-Wise Source Summary',
    citation: `${book.title} • ${citedPages.slice(0, 5).map((p) => `p.${p}`).join(', ')}`,
    extracted: extractedLines.join('\n'),
    explanation: summaryLines.join('\n'),
    engineNote: '',
    citedPages,
    offerPdfReader: true,
    actionPage: citedPages[0] || 1,
  };
}

export async function buildGroundedBookAnswer({
  book,
  bookIndex,
  diagrams = [],
  puzzles = [],
  bookmarks = [],
  question,
  domain,
  geminiKey = '',
}) {
  if (!book) {
    return {
      sourceTag: 'No Book Selected',
      citation: 'Digital Library',
      extracted: 'No book is currently selected.',
      explanation: 'Upload a chess PDF or choose a book from your library first.',
      engineNote: '',
      citedPages: [],
    };
  }

  const qLower = String(question || '').toLowerCase();
  const bookDiagrams = diagrams.filter((d) => d.bookId === book.id);
  const bookPuzzles = puzzles.filter((z) => z.bookId === book.id);
  const bookBookmarks = bookmarks.filter((m) => m.bookId === book.id);
  const chapters = (bookIndex?.chapters?.length ? bookIndex.chapters : book.chapters) || [];
  const extractedExercises = bookIndex?.exercises || [];

  // 1. Honest failure reporting when extraction or IndexedDB lookup failed
  if (book.hasLocalPdf) {
    if (!bookIndex) {
      return {
        sourceTag: 'IndexedDB PDF Unavailable',
        citation: book.title,
        extracted: `Could not retrieve PDF bytes or indexed text for "${book.title}" (bookId: ${book.id}) from IndexedDB.`,
        explanation: 'The browser may have cleared IndexedDB or this entry was synced without the binary PDF file. Open PDF Reader or re-attach the PDF from Digital Library.',
        engineNote: '',
        citedPages: [book.currentPage || 1],
        offerPdfReader: true,
        actionPage: book.currentPage || 1,
      };
    }
    if (!bookIndex.ok) {
      return {
        sourceTag: 'PDF Extraction Failed',
        citation: book.title,
        extracted: `PDF extraction failed: ${bookIndex.errorReason || 'Unable to parse PDF content.'}`,
        explanation: 'Because text extraction failed, ChessLab refused to generate generic advice or arbitrary engine moves. Open the PDF Reader to view the pages directly.',
        engineNote: '',
        citedPages: [book.currentPage || 1],
        offerPdfReader: true,
        actionPage: book.currentPage || 1,
      };
    }
    if (bookIndex.totalChars < 40 || bookIndex.readablePages === 0) {
      const ocrFailDetail = bookIndex.ocrError ? ` OCR attempt reported: ${bookIndex.ocrError}.` : '';
      return {
        sourceTag: 'Scanned PDF — No Readable Text',
        citation: `${book.title} (${bookIndex.pageCount} pages)`,
        extracted: `Extracted ${bookIndex.totalChars} text characters across ${bookIndex.pageCount} pages (0 readable text or OCR pages).${ocrFailDetail}`,
        explanation: 'This PDF appears to be a scanned/image-only document whose text could not be decoded automatically here. Open the Split-Screen PDF Reader to inspect pages visually, or open Diagram Recognition to reconstruct a position manually.',
        engineNote: '',
        citedPages: [book.currentPage || 1],
        offerPdfReader: true,
        needsManualDiagram: true,
        actionPage: book.currentPage || 1,
      };
    }
  }

  const reqChap = extractRequestedChapterNum(question);
  const wantsChapterSummary =
    /\b(chapter-?wise|by chapter|chapters?|summarize|summary|main concepts|table of contents|outline)\b/i.test(qLower) ||
    (Boolean(reqChap) && /\b(what|about|cover|teach|summary|explain|concepts)\b/i.test(qLower));

  if (wantsChapterSummary && (book.hasLocalPdf ? bookIndex?.pages?.length > 0 : chapters.length > 0)) {
    const chapRes = buildChapterSummaryResult(book, bookIndex, chapters, reqChap);
    if (chapRes.sourceTag === 'Chapter Not Found' || (chapRes.sourceTag === 'Chapter structure not detected' && !bookIndex?.readablePages)) {
      return chapRes;
    }
    if (!geminiKey) {
      return {
        ...chapRes,
        offerSettings: true,
        explanation: `${chapRes.explanation}\n\nAI Synthesis Note: No Gemini API key is configured in Settings, so only retrieved source content is shown above. Add your Gemini API key in Settings & Cloud for AI-generated synthesis.`,
      };
    }
    const gemRes = await queryGeminiGrounded(geminiKey, book, chapRes.extracted, question, domain, null);
    if (gemRes.ok) {
      return { ...chapRes, sourceTag: 'Gemini + Extracted Chapters', explanation: gemRes.text };
    }
    return {
      ...chapRes,
      explanation: `${chapRes.explanation}\n\nGemini request failed (${gemRes.error}). Showing extracted source structure only.`,
    };
  }

  // 2. Retrieve actual PDF pages & extracted exercises
  const retrievedPages = book.hasLocalPdf
    ? retrieveRelevantPages(bookIndex, question, domain, chapters)
    : [];

  const qTerms = tokenizeQuery(question);
  const reqPages = extractRequestedPages(question);

  const matchedBookExercises = extractedExercises.filter((ex) => {
    const txt = `${ex.puzzleNumber} ${ex.chapter} ${ex.extractedText} p.${ex.pageNumber}`.toLowerCase();
    return qTerms.some((t) => txt.includes(t)) || reqPages.includes(ex.pageNumber);
  });
  const matchedPuzzles = bookPuzzles.filter((z) => {
    const txt = `${z.puzzleNumber} ${z.theme} ${z.chapter} ${z.bookExplanation} p.${z.pageNumber}`.toLowerCase();
    return qTerms.some((t) => txt.includes(t)) || reqPages.includes(z.pageNumber);
  });
  const matchedDiagrams = bookDiagrams.filter((d) => {
    const txt = `${d.diagramLabel} ${d.chapter} ${d.extractedText} p.${d.pageNumber}`.toLowerCase();
    return qTerms.some((t) => txt.includes(t)) || reqPages.includes(d.pageNumber);
  });

  const citedPageSet = new Set();
  const extractedSegments = [];

  for (const rp of retrievedPages) {
    citedPageSet.add(rp.pageNumber);
    const ocrBadge = rp.source === 'OCR' ? ' • OCR' : '';
    extractedSegments.push(`[p.${rp.pageNumber}${ocrBadge}] ${rp.snippet}`);
  }
  for (const ex of matchedBookExercises.slice(0, 2)) {
    citedPageSet.add(ex.pageNumber);
    const solPart = ex.rawSolutionText ? ` | ${ex.rawSolutionText}` : '';
    extractedSegments.push(`[p.${ex.pageNumber} • ${ex.puzzleNumber}] ${ex.extractedText.slice(0, 220)}${solPart}`);
  }
  for (const z of matchedPuzzles.slice(0, 2)) {
    citedPageSet.add(z.pageNumber);
    extractedSegments.push(`[p.${z.pageNumber} • ${z.puzzleNumber}] ${z.theme}: ${z.bookExplanation} (Solution: ${z.solutionMoves.join(' ')})`);
  }
  for (const d of matchedDiagrams.slice(0, 2)) {
    citedPageSet.add(d.pageNumber);
    extractedSegments.push(`[p.${d.pageNumber} • ${d.diagramLabel}] ${d.extractedText}`);
  }
  if (extractedSegments.length === 0 && !book.hasLocalPdf) {
    const p1 = chapters[0]?.startPage || 1;
    citedPageSet.add(p1);
    extractedSegments.push(`[p.${p1}] ${book.aiOverview}`);
    bookBookmarks.slice(0, 1).forEach((m) => {
      citedPageSet.add(m.pageNumber);
      extractedSegments.push(`[p.${m.pageNumber} Bookmark] ${m.highlightText}`);
    });
  }

  const citedPages = Array.from(citedPageSet).sort((a, b) => a - b);
  const extractedText = extractedSegments.join('\n\n') || 'No matching passage found in indexed pages.';

  // 3. Optional Chess-Engine Analysis ONLY when a verified source position exists
  const asksPosition = /\b(position|diagram|fen|pgn|best move|move|play|solution|answer|evaluate|analysis|white to|black to|mate|tactic|sacrifice)\b/i.test(qLower);
  let verifiedPos = null;
  let needsManualDiagram = false;

  if (asksPosition) {
    if (matchedDiagrams[0] && validateFen(matchedDiagrams[0].fen).valid) {
      verifiedPos = { fen: matchedDiagrams[0].fen, pageNumber: matchedDiagrams[0].pageNumber };
    } else if (matchedPuzzles[0] && validateFen(matchedPuzzles[0].fen).valid) {
      verifiedPos = { fen: matchedPuzzles[0].fen, pageNumber: matchedPuzzles[0].pageNumber };
    } else if (matchedBookExercises[0]?.fen && validateFen(matchedBookExercises[0].fen).valid) {
      verifiedPos = { fen: matchedBookExercises[0].fen, pageNumber: matchedBookExercises[0].pageNumber };
    } else {
      for (const rp of retrievedPages) {
        const found = findPositionInPageText(rp.text);
        if (found) {
          verifiedPos = { ...found, pageNumber: rp.pageNumber };
          break;
        }
      }
    }

    if (!verifiedPos) {
      const mentionsDiagram = retrievedPages.some((rp) => /\b(diagram|white|black|exercise|position|fig\.?)\b/i.test(rp.text));
      if (mentionsDiagram || asksPosition) needsManualDiagram = true;
    }
  }

  let engineNote = '';
  if (verifiedPos) {
    const board = parseFen(verifiedPos.fen);
    if (board) {
      const eng = analyzePosition(board, 2);
      engineNote = `Position verified from p.${verifiedPos.pageNumber} (FEN: ${verifiedPos.fen}). Local Engine Eval: ${eng.evalLabel}, top engine candidate: ${eng.bestMoveSan} (${eng.openingName}). Note: Engine evaluation is separate from the author's prose.`;
    }
  }

  // 4. AI Explanation strictly grounded in retrieved source material
  let explanation = '';
  let sourceTag = 'Extracted Source Only';
  let offerSettings = false;

  if (!geminiKey) {
    offerSettings = true;
    const citeStr = citedPages.length ? citedPages.map((p) => `p.${p}`).join(', ') : 'source';
    explanation = retrievedPages.length > 0
      ? `No Gemini API key is configured in Settings & Cloud, so AI explanation could not be generated. The verbatim passage(s) retrieved from "${book.title}" (${citeStr}) are shown above. Add your Gemini API key in Settings to synthesize AI explanations grounded in these pages.`
      : `No Gemini API key is configured in Settings & Cloud and no matching passage was found in "${book.title}". Add a Gemini key in Settings or open the PDF Reader.`;
  } else if (retrievedPages.length > 0 || matchedPuzzles.length > 0 || !book.hasLocalPdf) {
    const gemRes = await queryGeminiGrounded(
      geminiKey,
      book,
      extractedText,
      question,
      domain,
      verifiedPos ? `Verified source FEN on p.${verifiedPos.pageNumber}: ${verifiedPos.fen}` : null
    );
    if (gemRes.ok) {
      explanation = gemRes.text;
      sourceTag = 'Gemini + PDF Grounded';
    } else {
      const citeStr = citedPages.length ? citedPages.map((p) => `p.${p}`).join(', ') : 'source';
      explanation = `Gemini AI explanation failed (${gemRes.error}). Showing retrieved source passages from "${book.title}" (${citeStr}) above without fabricated AI commentary.`;
    }
  } else {
    explanation = `No matching passages were retrieved from indexed pages of "${book.title}".${bookIndex?.unscannedPages?.length ? ` (${bookIndex.unscannedPages.length} unscanned page(s) remain — run OCR Next Pages or open PDF Reader.)` : ' Open PDF Reader to inspect the book directly.'}`;
  }

  if (needsManualDiagram) {
    const targetPg = citedPages[0] || book.currentPage || 1;
    explanation += ` Note: No verified FEN or complete legal move sequence was found in the extracted text for a diagram on p.${targetPg}, so ChessLab omitted engine analysis. Verify the diagram manually in Diagram Recognition or view p.${targetPg} in PDF Reader.`;
  }

  return {
    sourceTag,
    citation: `${book.title} • ${citedPages.length ? citedPages.map((p) => `p.${p}`).join(', ') : 'Indexed'}`,
    extracted: extractedText,
    explanation,
    engineNote,
    verifiedFen: verifiedPos?.fen || null,
    citedPages,
    offerPdfReader: true,
    offerSettings,
    needsManualDiagram,
    actionPage: citedPages[0] || book.currentPage || 1,
  };
}

async function queryGeminiGrounded(apiKey, book, extractedContext, question, domain, verifiedPosText) {
  try {
    const prompt = [
      `You are ChessLab AI answering strictly from "${book.title}".`,
      `Domain: ${domain}.`,
      `RULES:`,
      `1. Answer ONLY from the extracted book passages below. Never invent chapters, pages, FENs, moves, or solutions.`,
      `2. Cite original PDF page numbers like (p. 12) for every point.`,
      `3. If the passages omit something or an image diagram cannot be read, state that limitation clearly.`,
      `4. Never attribute an engine suggestion to the book's author.`,
      verifiedPosText ? `VERIFIED POSITION:\n${verifiedPosText}` : '',
      `EXTRACTED BOOK PASSAGES:\n${extractedContext.slice(0, 6000)}`,
      `USER QUESTION: ${question}`,
    ].filter(Boolean).join('\n\n');

    const res = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(apiKey)}`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
        }),
      }
    );
    const json = await res.json().catch(() => ({}));
    if (!res.ok) {
      return { ok: false, error: json?.error?.message || `HTTP ${res.status}` };
    }
    const text = json?.candidates?.[0]?.content?.parts?.[0]?.text || '';
    if (!text) return { ok: false, error: 'Empty response returned by Gemini API' };
    return { ok: true, text };
  } catch (err) {
    return { ok: false, error: err?.message || 'Network error calling Gemini API' };
  }
}
